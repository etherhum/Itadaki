package fr.epita.gitpushforce.itadaki.mapper;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import fr.epita.gitpushforce.itadaki.ai.output.PlateRecognition;
import fr.epita.gitpushforce.itadaki.ai.output.PlateRecognition.RecognizedIngredient;
import fr.epita.gitpushforce.itadaki.component.MealScoreCalculator;
import fr.epita.gitpushforce.itadaki.dto.AiStats;
import fr.epita.gitpushforce.itadaki.model.FoodReference;
import fr.epita.gitpushforce.itadaki.model.UserProfile;
import fr.epita.gitpushforce.itadaki.model.enums.FoodSource;
import fr.epita.gitpushforce.itadaki.model.enums.ItemSource;
import fr.epita.gitpushforce.itadaki.service.impl.ProfileServiceImpl;

import static org.assertj.core.api.Assertions.assertThat;

class AnalysisAssemblerTest {

    private final AnalysisAssembler assembler = new AnalysisAssembler(new MealScoreCalculator());
    private final fr.epita.gitpushforce.itadaki.dto.NutritionTargets targets = ProfileServiceImpl.targets(new UserProfile());

    private static RecognizedIngredient ing(String name, double grams, double kcal, double p, double c, double f) {
        return new RecognizedIngredient(name, grams, kcal, p, c, f, 1, 0.8);
    }

    private static PlateRecognition plate(String dish, RecognizedIngredient... ingredients) {
        return new PlateRecognition(true, dish, "desc", "française", 0.8, List.of(ingredients), List.of(), "");
    }

    private static FoodReference ref(String code, String name, FoodSource source, double kcal, double p, double c,
            double f) {
        var r = new FoodReference();
        r.setCode(code);
        r.setName(name);
        r.setSource(source);
        r.setKcal100g(kcal);
        r.setProteins100g(p);
        r.setCarbs100g(c);
        r.setFat100g(f);
        r.setFiber100g(0.5);
        return r;
    }

    @Test
    void groundedIngredientUsesTheReferenceTimesTheEstimatedGrams() {
        var rice = ing("riz blanc cuit", 200, 130, 2.7, 28, 0.3);
        var reference = ref("gen-riz", "Riz blanc cuit", FoodSource.GENERIC, 130, 2.7, 28, 0.3);

        var a = assembler.assemble(plate("Riz", rice), Map.of("riz blanc cuit", reference), AiStats.NONE, targets);

        var item = a.getItems().getFirst();
        assertThat(item.getSource()).isEqualTo(ItemSource.GENERIC);
        assertThat(item.getFoodCode()).isEqualTo("gen-riz");
        assertThat(item.getNutrients().kcal()).isEqualTo(260);
        assertThat(a.getTotals().kcal()).isEqualTo(260);
        assertThat(a.getTotalGrams()).isEqualTo(200);
    }

    @Test
    void withoutReferenceTheModelEstimateIsKept() {
        var a = assembler.assemble(plate("Salade", ing("salade verte", 100, 20, 1.5, 2.5, 0.2)), Map.of(),
                AiStats.NONE, targets);

        var item = a.getItems().getFirst();
        assertThat(item.getSource()).isEqualTo(ItemSource.AI_ESTIMATE);
        assertThat(item.getNutrients().kcal()).isEqualTo(20);
        assertThat(a.getWarnings()).anyMatch(w -> w.contains("estimées par l'IA"));
    }

    @Test
    void inconsistentKcalAreReplacedByTheAtwaterComputation() {
        // 900 kcal annoncées pour 10 g de protéines + 10 g de glucides : Atwater donne 80 kcal / 100 g
        var a = assembler.assemble(plate("Mystère", ing("chose", 100, 900, 10, 10, 0)), Map.of(), AiStats.NONE, targets);
        assertThat(a.getItems().getFirst().getNutrients().kcal()).isEqualTo(80);
    }

    @Test
    void kcalPer100gAreCappedAt900WhenNoMacrosContradictThem() {
        var a = assembler.assemble(plate("Huile", ing("huile", 100, 5000, 0, 0, 0)), Map.of(), AiStats.NONE, targets);
        assertThat(a.getItems().getFirst().getNutrients().kcal()).isEqualTo(900);
    }

    @Test
    void dryReferenceForACookedFoodIsDiscarded() {
        // riz cuit estimé à 130 kcal/100 g, mais la référence trouvée est du riz sec (350 kcal) : ratio > 2,5
        var rice = ing("riz", 150, 130, 2.7, 28, 0.3);
        var dry = ref("3017", "Riz long grain", FoodSource.OFF_DUMP, 350, 7, 78, 0.6);

        var a = assembler.assemble(plate("Riz", rice), Map.of("riz", dry), AiStats.NONE, targets);

        var item = a.getItems().getFirst();
        assertThat(item.getSource()).isEqualTo(ItemSource.AI_ESTIMATE);
        assertThat(item.getNote()).contains("écartée");
        assertThat(item.getNutrients().kcal()).isEqualTo(Math.round(130 * 1.5));
    }

    @Test
    void sauceReferenceIsKeptEvenWhenMuchMoreCaloricThanTheEstimate() {
        var sauce = ing("sauce blanche", 30, 100, 1, 5, 8);
        var mayo = ref("3018", "Sauce blanche", FoodSource.OFF_DUMP, 400, 1, 5, 42);

        var a = assembler.assemble(plate("Kebab", sauce), Map.of("sauce blanche", mayo), AiStats.NONE, targets);

        assertThat(a.getItems().getFirst().getSource()).isEqualTo(ItemSource.OFF_DUMP);
    }

    @Test
    void invalidIngredientsAreSkipped() {
        var a = assembler.assemble(plate("Plat", ing("  ", 100, 100, 1, 1, 1), ing("vide", 0, 100, 1, 1, 1),
                ing(null, 50, 100, 1, 1, 1), ing("pain", 80, 250, 8, 50, 2)), Map.of(), AiStats.NONE, targets);
        assertThat(a.getItems()).extracting(i -> i.getName()).containsExactly("pain");
    }

    @Test
    void absurdGramsAreCappedAtTwoKilos() {
        var a = assembler.assemble(plate("Plat", ing("riz", 5000, 130, 2.7, 28, 0.3)), Map.of(), AiStats.NONE, targets);
        assertThat(a.getItems().getFirst().getGrams()).isEqualTo(2000);
        assertThat(a.getWarnings()).anyMatch(w -> w.contains("Poids total élevé"));
    }

    @Test
    void emptyPlateWarnsAndFallsBackOnTheDishName() {
        var rec = new PlateRecognition(true, "  ", "", "", 3.0, List.of(), List.of("a", "b", "c", "d"), " ");
        var a = assembler.assemble(rec, Map.of(), AiStats.NONE, targets);

        assertThat(a.getDishName()).isEqualTo("Plat non identifié");
        assertThat(a.getConfidence()).isEqualTo(1.0);
        assertThat(a.getAlternatives()).hasSize(3);
        assertThat(a.getChangeSummary()).isNull();
        assertThat(a.getWarnings()).contains("Aucun ingrédient identifié");
    }

    @Test
    void totalsScoreAndStatsAreFilledIn() {
        var stats = new AiStats("gemma4", 1234, 300, 80);
        var a = assembler.assemble(plate("Poulet riz", ing("poulet", 150, 165, 31, 0, 3.6),
                ing("riz", 150, 130, 2.7, 28, 0.3)), Map.of(), stats, targets);

        assertThat(a.getTotals().kcal()).isBetween(430.0, 450.0);
        assertThat(a.getHealthScore()).isBetween(0, 100);
        assertThat(a.getHealthGrade()).isIn("A", "B", "C", "D", "E");
        assertThat(a.getAiModel()).isEqualTo("gemma4");
        assertThat(a.getDurationMs()).isEqualTo(1234);
        assertThat(a.getPromptTokens()).isEqualTo(300);
        assertThat(a.getCompletionTokens()).isEqualTo(80);
    }

    @Test
    void veryHighTotalRaisesAWarning() {
        var a = assembler.assemble(plate("Festin", ing("pizza", 900, 270, 11, 33, 10), ing("frites", 800, 312, 3.4, 41, 15)),
                Map.of(), AiStats.NONE, targets);
        assertThat(a.getWarnings()).anyMatch(w -> w.contains("Total très élevé"));
    }
}
