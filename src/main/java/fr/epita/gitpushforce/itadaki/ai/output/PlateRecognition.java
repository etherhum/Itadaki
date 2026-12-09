package fr.epita.gitpushforce.itadaki.ai.output;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;

/**
 * Sortie structurée de l'étape vision : ce que le modèle voit dans l'assiette.
 * Spring AI génère un schéma JSON à partir de ce record (les descriptions viennent de
 * {@code @JsonPropertyDescription}), l'ajoute au prompt, puis convertit la réponse JSON en objet Java.
 */
public record PlateRecognition(
        @JsonPropertyDescription("true si la photo montre un plat ou de la nourriture, false sinon") boolean containsFood,
        @JsonPropertyDescription("Nom du plat en français, court et précis (ex. 'Poke bowl au saumon')") String dishName,
        @JsonPropertyDescription("Description en une ou deux phrases de ce qui est visible dans l'assiette") String description,
        @JsonPropertyDescription("Cuisine ou origine probable (française, japonaise, libanaise...)") String cuisine,
        @JsonPropertyDescription("Confiance globale dans l'identification, entre 0 et 1") double confidence,
        @JsonPropertyDescription("Ingrédients visibles avec leur portion estimée") List<RecognizedIngredient> ingredients,
        @JsonPropertyDescription("Autres plats plausibles si l'identification est incertaine (3 maximum)") List<String> alternatives,
        @JsonPropertyDescription("Si c'est une ré-analyse : ce qui a changé par rapport à l'analyse précédente et pourquoi. Sinon chaîne vide.") String changeSummary) {

    public record RecognizedIngredient(
            @JsonPropertyDescription("Nom de l'ingrédient en français, simple et générique, avec son mode de cuisson (ex. 'riz blanc cuit', 'blanc de poulet rôti')") String name,
            @JsonPropertyDescription("Poids estimé dans l'assiette, en grammes") double grams,
            @JsonPropertyDescription("Estimation des kcal pour 100 g de cet ingrédient tel que servi") double kcalPer100g,
            @JsonPropertyDescription("Protéines pour 100 g, en grammes") double proteinsPer100g,
            @JsonPropertyDescription("Glucides pour 100 g, en grammes") double carbsPer100g,
            @JsonPropertyDescription("Lipides pour 100 g, en grammes") double fatPer100g,
            @JsonPropertyDescription("Fibres pour 100 g, en grammes") double fiberPer100g,
            @JsonPropertyDescription("Confiance dans l'identification de cet ingrédient, entre 0 et 1") double confidence) {
    }

    /** Constructeur compact : le modèle omet parfois une liste, on la remplace par une liste vide. */
    public PlateRecognition {
        ingredients = ingredients == null ? List.of() : ingredients;
        alternatives = alternatives == null ? List.of() : alternatives;
    }
}
