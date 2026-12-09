package fr.epita.gitpushforce.itadaki.food;

/** Provenance d'une référence nutritionnelle. */
public enum FoodSource {
    /** Aliments génériques cuisinés (valeurs moyennes type Ciqual), prioritaires pour les plats. */
    GENERIC,
    /** Extrait filtré du dump Open Food Facts embarqué dans l'application. */
    OFF_DUMP
}
