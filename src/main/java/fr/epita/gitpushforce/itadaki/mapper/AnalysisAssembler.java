package fr.epita.gitpushforce.itadaki.mapper;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

import fr.epita.gitpushforce.itadaki.ai.output.PlateRecognition;
import fr.epita.gitpushforce.itadaki.component.MealScoreCalculator;
import fr.epita.gitpushforce.itadaki.dto.AiStats;
import fr.epita.gitpushforce.itadaki.dto.NutritionTargets;
import fr.epita.gitpushforce.itadaki.model.Analysis;
import fr.epita.gitpushforce.itadaki.model.AnalysisItem;
import fr.epita.gitpushforce.itadaki.model.FoodReference;
import fr.epita.gitpushforce.itadaki.model.Nutrients;
import fr.epita.gitpushforce.itadaki.model.enums.FoodSource;
import fr.epita.gitpushforce.itadaki.model.enums.ItemSource;
import fr.epita.gitpushforce.itadaki.util.TextNormalizer;

import lombok.RequiredArgsConstructor;

/**
 * Construit une {@link Analysis} à partir de ce que le modèle a vu et des aliments de référence choisis.
 * Principe : le modèle perçoit (quels aliments, combien de grammes), Java calcule (calories, macros, totaux).
 * Un LLM est mauvais en calcul : on ne lui demande jamais d'additionner.
 */
@RequiredArgsConstructor
@Component
public class AnalysisAssembler {

    /** Écart toléré entre l'estimation visuelle et la référence avant de soupçonner une erreur cru/cuit. */
    private static final double MAX_REFERENCE_RATIO = 2.5;

    private final MealScoreCalculator scorer;

    public Analysis assemble(PlateRecognition rec, Map<String, FoodReference> grounding, AiStats stats,
            NutritionTargets targets) {
        var analysis = new Analysis();
        analysis.setDishName(blankTo(rec.dishName(), "Plat non identifié"));
        analysis.setDescription(rec.description());
        analysis.setCuisine(rec.cuisine());
        analysis.setConfidence(clamp01(rec.confidence()));
        analysis.setAlternatives(new ArrayList<>(rec.alternatives().stream().filter(a -> a != null && !a.isBlank()).limit(3).toList()));
        analysis.setChangeSummary(rec.changeSummary() == null || rec.changeSummary().isBlank() ? null : rec.changeSummary());
        analysis.setCreatedAt(Instant.now());

        for (var ing : rec.ingredients()) {
            if (ing.name() == null || ing.name().isBlank() || ing.grams() <= 0) {
                continue;
            }
            var item = new AnalysisItem();
            item.setName(ing.name().strip());
            item.setGrams(Math.round(Math.min(ing.grams(), 2000)));
            item.setConfidence(clamp01(ing.confidence()));

            FoodReference ref = grounding.get(ing.name());
            double estimatedKcal100 = estimatedKcal100(ing);
            if (ref != null && plausible(ref, ing.name(), estimatedKcal100)) {
                // Cas normal : valeurs de la base (pour 100 g) × grammes estimés par le modèle
                item.setNutrients(ref.forGrams(item.getGrams()));
                item.setSource(ItemSource.valueOf(ref.getSource().name()));
                item.setFoodCode(ref.getCode());
                item.setFoodName(ref.getName() + (ref.getBrands() == null ? "" : " (" + ref.getBrands() + ")"));
            } else {
                // Pas de référence fiable : on garde l'estimation du modèle
                item.setNutrients(Nutrients.forGrams(item.getGrams(), estimatedKcal100,
                        Math.max(0, ing.proteinsPer100g()), Math.max(0, ing.carbsPer100g()), Math.max(0, ing.fatPer100g()), Math.max(0, ing.fiberPer100g())));
                item.setSource(ItemSource.AI_ESTIMATE);
                if (ref != null) {
                    item.setNote("Référence « " + ref.getName() + " » écartée (" + Math.round(ref.getKcal100g())
                            + " kcal/100 g, incohérent avec l'aliment servi)");
                }
            }
            analysis.addItem(item);
        }
        recomputeTotals(analysis, targets);
        applyStats(analysis, stats);
        return analysis;
    }

    /** Totaux, poids, score et avertissements de cohérence. */
    public void recomputeTotals(Analysis analysis, NutritionTargets targets) {
        Nutrients totals = analysis.getItems().stream().map(AnalysisItem::getNutrients).reduce(Nutrients.ZERO, Nutrients::plus).rounded();
        analysis.setTotals(totals);
        analysis.setTotalGrams(analysis.getItems().stream().mapToDouble(AnalysisItem::getGrams).sum());

        List<String> warnings = new ArrayList<>();
        if (analysis.getItems().isEmpty()) {
            warnings.add("Aucun ingrédient identifié");
        }
        if (totals.kcal() > 2000) {
            warnings.add("Total très élevé (" + Math.round(totals.kcal()) + " kcal) : vérifiez les portions");
        }
        if (analysis.getTotalGrams() > 1500) {
            warnings.add("Poids total élevé (" + Math.round(analysis.getTotalGrams()) + " g) : vérifiez les portions");
        }
        long estimated = analysis.getItems().stream().filter(i -> i.getSource() == ItemSource.AI_ESTIMATE).count();
        if (estimated > 0 && estimated == analysis.getItems().size()) {
            warnings.add("Valeurs estimées par l'IA, aucune référence trouvée dans Open Food Facts");
        }
        analysis.setWarnings(warnings);

        var score = scorer.score(totals, analysis.getItems().stream()
                .map(i -> new MealScoreCalculator.Ingredient(i.getName(), i.getGrams())).toList(), targets);
        analysis.setHealthScore(score.score());
        analysis.setHealthGrade(score.grade());
    }

    public static void applyStats(Analysis analysis, AiStats stats) {
        analysis.setAiModel(stats.model());
        analysis.setDurationMs(stats.durationMs());
        analysis.setPromptTokens(stats.promptTokens());
        analysis.setCompletionTokens(stats.completionTokens());
    }

    /**
     * kcal/100 g estimées par le modèle. Contrôle de cohérence d'Atwater : 1 g de protéines ou de glucides = 4 kcal,
     * 1 g de lipides = 9 kcal. Si les kcal annoncées s'écartent de plus de 30 % de ce calcul, on prend le calcul.
     */
    private static double estimatedKcal100(PlateRecognition.RecognizedIngredient ing) {
        double atwater = 4 * Math.max(0, ing.proteinsPer100g()) + 4 * Math.max(0, ing.carbsPer100g()) + 9 * Math.max(0, ing.fatPer100g());
        double kcal = ing.kcalPer100g();
        if (kcal <= 0 || (atwater > 0 && Math.abs(kcal - atwater) / atwater > 0.3)) {
            return atwater;
        }
        return Math.min(kcal, 900);
    }

    /** Sauces et matières grasses : très caloriques par nature, le modèle les sous-estime souvent. */
    private static final Pattern ENERGY_DENSE = Pattern.compile(
            "sauce|mayo|aioli|vinaigrette|huile|beurre|creme|pesto|samourai|algerienne|andalouse|"
                    + "biggy|barbecue|bbq|tartare|bearnaise|ketchup|dressing|fromage|cheddar|chocolat|noix|cacahuete");

    private static boolean plausible(FoodReference ref, String ingredientName, double estimatedKcal100) {
        // Les références génériques sont déjà « tel que servi » : pas de risque cru/cuit.
        if (ref.getSource() == FoodSource.GENERIC || ENERGY_DENSE.matcher(TextNormalizer.normalize(ingredientName)).find()) {
            return true;
        }
        double referenceKcal100 = ref.getKcal100g();
        if (estimatedKcal100 <= 20 || referenceKcal100 <= 20) {
            return true; // légumes, boissons : ratio non significatif
        }
        // Seul cas écarté : référence bien plus calorique que l'aliment servi (produit sec ou cru :
        // riz sec 350 kcal vs riz cuit 130). Une référence plus légère est jugée plus fiable que l'œil du modèle.
        return referenceKcal100 / estimatedKcal100 < MAX_REFERENCE_RATIO;
    }

    private static double clamp01(double v) {
        return Math.max(0, Math.min(1, v));
    }

    private static String blankTo(String s, String fallback) {
        return s == null || s.isBlank() ? fallback : s.strip();
    }
}
