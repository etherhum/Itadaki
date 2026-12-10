package fr.epita.gitpushforce.itadaki.model.enums;

/** Origine d'une tentative d'analyse. */
public enum AnalysisTrigger {
    /** Première analyse de la photo par l'IA. */
    INITIAL,
    /** Ré-analyse par l'IA après « ce n'est pas ça, c'est … ». */
    CORRECTION,
    /** Valeurs saisies ou ajustées à la main par l'utilisateur (sans IA). */
    MANUAL_EDIT
}
