package fr.epita.gitpushforce.itadaki.common;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/**
 * Valeurs nutritionnelles d'une portion (ou pour 100 g selon le contexte).
 * Embeddable JPA réutilisé par les analyses et les ingrédients.
 */
@Embeddable
public record Nutrients(
        @Column(name = "kcal") double kcal,
        @Column(name = "proteins_g") double proteins,
        @Column(name = "carbs_g") double carbs,
        @Column(name = "fat_g") double fat,
        @Column(name = "fiber_g") double fiber) {

    public static final Nutrients ZERO = new Nutrients(0, 0, 0, 0, 0);

    /** Valeurs pour {@code grams} grammes à partir de valeurs pour 100 g. */
    public static Nutrients forGrams(double grams, double kcal100, double p100, double c100, double f100, double fib100) {
        double k = grams / 100.0;
        return new Nutrients(kcal100 * k, p100 * k, c100 * k, f100 * k, fib100 * k).rounded();
    }

    public Nutrients plus(Nutrients o) {
        return new Nutrients(kcal + o.kcal, proteins + o.proteins, carbs + o.carbs, fat + o.fat, fiber + o.fiber);
    }

    public Nutrients minus(Nutrients o) {
        return new Nutrients(kcal - o.kcal, proteins - o.proteins, carbs - o.carbs, fat - o.fat, fiber - o.fiber).rounded();
    }

    public Nutrients scale(double factor) {
        return new Nutrients(kcal * factor, proteins * factor, carbs * factor, fat * factor, fiber * factor).rounded();
    }

    /** Énergie recalculée par les coefficients d'Atwater (4/4/9 kcal par g). */
    public double atwaterKcal() {
        return 4 * proteins + 4 * carbs + 9 * fat;
    }

    public Nutrients rounded() {
        return new Nutrients(Math.round(kcal), r1(proteins), r1(carbs), r1(fat), r1(fiber));
    }

    private static double r1(double v) {
        return Math.round(v * 10) / 10.0;
    }
}
