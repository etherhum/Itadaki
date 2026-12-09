package fr.epita.gitpushforce.itadaki.profile;

/** Objectifs journaliers calculés à partir du profil. */
public record NutritionTargets(
        int bmr,
        int tdee,
        int kcal,
        int proteinsG,
        int carbsG,
        int fatG,
        int fiberG,
        boolean custom) {
}
