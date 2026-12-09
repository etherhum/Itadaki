package fr.epita.gitpushforce.itadaki.ai.output;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;

/** Bilan et conseils d'habitudes saines générés par l'IA à partir de l'historique. */
public record HealthInsights(
        @JsonPropertyDescription("Bilan bienveillant de la période en 2 ou 3 phrases, en français, chiffres à l'appui") String summary,
        @JsonPropertyDescription("Points positifs observés") List<String> strengths,
        @JsonPropertyDescription("3 à 5 conseils concrets et personnalisés") List<Tip> tips) {

    public record Tip(
            @JsonPropertyDescription("Titre court du conseil") String title,
            @JsonPropertyDescription("Conseil concret et actionnable, 1 à 2 phrases") String advice,
            @JsonPropertyDescription("Thème : PROTEINES, LEGUMES, SUCRES, GRAS, HYDRATATION, REGULARITE, PORTIONS ou AUTRE") String category) {
    }
}
