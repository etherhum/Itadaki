package fr.epita.gitpushforce.itadaki.model.enums;

/** Niveau d'activité physique et facteur multiplicateur du métabolisme de base. */
public enum ActivityLevel {
    SEDENTARY(1.2), LIGHT(1.375), MODERATE(1.55), ACTIVE(1.725), VERY_ACTIVE(1.9);

    private final double factor;

    ActivityLevel(double factor) {
        this.factor = factor;
    }

    public double factor() {
        return factor;
    }
}
