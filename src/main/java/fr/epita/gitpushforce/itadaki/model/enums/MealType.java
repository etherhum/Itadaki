package fr.epita.gitpushforce.itadaki.model.enums;

import java.time.LocalTime;

public enum MealType {
    BREAKFAST, LUNCH, SNACK, DINNER;

    /** Type de repas déduit de l'heure, quand l'utilisateur ne le précise pas. */
    public static MealType fromTime(LocalTime t) {
        int h = t.getHour();
        if (h >= 5 && h < 11) {
            return BREAKFAST;
        }
        if (h >= 11 && h < 15) {
            return LUNCH;
        }
        if (h >= 15 && h < 18) {
            return SNACK;
        }
        return DINNER;
    }
}
