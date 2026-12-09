package fr.epita.gitpushforce.itadaki.tracking;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import fr.epita.gitpushforce.itadaki.analysis.Dtos.MealSummary;
import fr.epita.gitpushforce.itadaki.common.Nutrients;
import fr.epita.gitpushforce.itadaki.profile.NutritionTargets;

public final class StatsDtos {

    private StatsDtos() {
    }

    /** Bilan d'une journée : totaux, objectifs, reste, repas. */
    public record DailySummary(
            LocalDate date,
            Nutrients totals,
            NutritionTargets targets,
            double kcalRemaining,
            int kcalProgressPct,
            int mealCount,
            Integer averageHealthScore,
            List<MealSummary> meals) {
    }

    /** Point d'une série temporelle (un jour). */
    public record DayPoint(LocalDate date, Nutrients totals, int mealCount, Integer averageHealthScore) {
    }

    public record Trend(LocalDate from, LocalDate to, int targetKcal, List<DayPoint> days) {
    }

    /** Synthèse d'une période. */
    public record PeriodSummary(
            LocalDate from,
            LocalDate to,
            int loggedDays,
            int totalMeals,
            Nutrients averagePerLoggedDay,
            Map<String, Integer> macroSplitPct,
            int daysWithinTarget,
            int currentStreak,
            Integer averageHealthScore,
            List<TopDish> topDishes,
            Map<String, Integer> mealsByType,
            int correctedMeals) {
    }

    public record MealBrief(String eatenAt, String mealType, String dish, Nutrients totals, int healthScore,
            List<String> ingredients) {
    }

    public record TopDish(String dishName, int count, double averageKcal) {
    }
}
