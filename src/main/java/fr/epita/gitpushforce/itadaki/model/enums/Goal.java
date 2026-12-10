package fr.epita.gitpushforce.itadaki.model.enums;

/** Objectif de poids et ajustement calorique journalier associé. */
public enum Goal {
    LOSE(-500), MAINTAIN(0), GAIN(300);

    private final int kcalAdjustment;

    Goal(int kcalAdjustment) {
        this.kcalAdjustment = kcalAdjustment;
    }

    public int kcalAdjustment() {
        return kcalAdjustment;
    }
}
