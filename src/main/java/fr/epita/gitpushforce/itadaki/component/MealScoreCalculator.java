package fr.epita.gitpushforce.itadaki.component;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Component;

import fr.epita.gitpushforce.itadaki.dto.MealScore;
import fr.epita.gitpushforce.itadaki.dto.NutritionTargets;
import fr.epita.gitpushforce.itadaki.model.Nutrients;
import fr.epita.gitpushforce.itadaki.util.TextNormalizer;

/**
 * Score « équilibre de l'assiette », inspiré des repères PNNS : densité en protéines, part des lipides,
 * fibres, présence de légumes/fruits et taille du repas par rapport à l'objectif journalier.
 * Déterministe et explicable (chaque point gagné ou perdu est justifié).
 */
@Component
public class MealScoreCalculator {

    private static final Set<String> PLANTS = Set.of("salade", "laitue", "tomate", "concombre", "carotte", "carottes",
            "haricot", "haricots", "brocoli", "courgette", "epinard", "epinards", "ratatouille", "poivron", "oignon",
            "champignon", "champignons", "avocat", "legume", "legumes", "chou", "aubergine", "petits", "pois", "edamame",
            "pomme", "banane", "orange", "fraise", "fraises", "fruit", "fruits", "raisin", "lentilles", "chiches",
            "radis", "betterave", "poireau", "asperge", "asperges", "salsa", "crudites", "mangue", "ananas", "kiwi");

    public record Ingredient(String name, double grams) {
    }

    public MealScore score(Nutrients totals, List<Ingredient> ingredients, NutritionTargets targets) {
        var plus = new ArrayList<String>();
        var minus = new ArrayList<String>();
        int score = 55;
        double kcal = Math.max(1, totals.kcal());

        double proteinShare = 4 * totals.proteins() / kcal;
        if (proteinShare >= 0.15 && proteinShare <= 0.40) {
            score += 12;
            plus.add("Bonne part de protéines (" + pct(proteinShare) + " de l'énergie)");
        } else if (proteinShare < 0.10) {
            score -= 10;
            minus.add("Peu de protéines (" + pct(proteinShare) + " de l'énergie)");
        }

        double fatShare = 9 * totals.fat() / kcal;
        if (fatShare > 0.45) {
            score -= 12;
            minus.add("Repas riche en lipides (" + pct(fatShare) + " de l'énergie)");
        } else if (fatShare <= 0.35) {
            score += 6;
            plus.add("Lipides modérés (" + pct(fatShare) + " de l'énergie)");
        }

        double fiberPer1000 = totals.fiber() / kcal * 1000;
        if (fiberPer1000 >= 14) {
            score += 10;
            plus.add("Riche en fibres (" + Math.round(totals.fiber()) + " g)");
        } else if (fiberPer1000 < 6) {
            score -= 6;
            minus.add("Pauvre en fibres (" + Math.round(totals.fiber()) + " g)");
        }

        double plantGrams = ingredients.stream()
                .filter(i -> TextNormalizer.normalize(i.name()).lines()
                        .flatMap(l -> java.util.Arrays.stream(l.split(" "))).anyMatch(PLANTS::contains))
                .mapToDouble(Ingredient::grams).sum();
        if (plantGrams >= 150) {
            score += 14;
            plus.add("Belle portion de légumes ou fruits (~" + Math.round(plantGrams) + " g)");
        } else if (plantGrams >= 60) {
            score += 6;
            plus.add("Un peu de légumes ou fruits (~" + Math.round(plantGrams) + " g)");
        } else {
            score -= 10;
            minus.add("Pas ou peu de légumes ni de fruits");
        }

        double mealTarget = targets.kcal() / 3.0;
        if (kcal > mealTarget * 1.5) {
            score -= 12;
            minus.add("Repas copieux : " + Math.round(kcal) + " kcal pour ~" + Math.round(mealTarget) + " visées par repas");
        } else if (kcal >= mealTarget * 0.5 && kcal <= mealTarget * 1.2) {
            score += 5;
            plus.add("Taille de repas adaptée à votre objectif");
        }

        score = Math.max(0, Math.min(100, score));
        return new MealScore(score, grade(score), plus, minus);
    }

    static String grade(int score) {
        if (score >= 80) {
            return "A";
        }
        if (score >= 65) {
            return "B";
        }
        if (score >= 50) {
            return "C";
        }
        if (score >= 35) {
            return "D";
        }
        return "E";
    }

    private static String pct(double v) {
        return Math.round(v * 100) + " %";
    }
}
