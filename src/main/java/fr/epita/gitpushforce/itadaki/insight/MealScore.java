package fr.epita.gitpushforce.itadaki.insight;

import java.util.List;

/** Score nutritionnel d'un repas (0-100), note A à E et justification lisible. */
public record MealScore(int score, String grade, List<String> positives, List<String> negatives) {
}
