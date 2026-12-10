package fr.epita.gitpushforce.itadaki.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import fr.epita.gitpushforce.itadaki.model.enums.ActivityLevel;
import fr.epita.gitpushforce.itadaki.model.enums.Goal;
import fr.epita.gitpushforce.itadaki.model.enums.Sex;

/** Profil éditable + objectifs calculés (en lecture seule). */
public record ProfileDto(
        @Size(max = 100) String displayName,
        @NotNull Sex sex,
        @Min(10) @Max(110) int age,
        @Min(100) @Max(250) double heightCm,
        @Min(25) @Max(350) double weightKg,
        @NotNull ActivityLevel activityLevel,
        @NotNull Goal goal,
        @Min(800) @Max(6000) Integer customKcalTarget,
        @Min(5) @Max(60) int proteinPct,
        @Min(5) @Max(80) int carbsPct,
        @Min(5) @Max(70) int fatPct,
        NutritionTargets targets) {
}
