package fr.epita.gitpushforce.itadaki.ai.output;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;

/**
 * Correction de l'utilisateur, transformée en instructions structurées par l'IA.
 * Rejouée comme contrainte dans toutes les ré-analyses suivantes de la même photo.
 */
public record CorrectionIntent(
        @JsonPropertyDescription("Reformulation courte, en français, de ce que l'utilisateur corrige, adressée à lui (ex. 'Le riz est en fait du quinoa')") String understood,
        @JsonPropertyDescription("Nouveau nom du plat si l'utilisateur l'indique, sinon chaîne vide") String dishName,
        @JsonPropertyDescription("Ingrédients mal identifiés et leur remplacement") List<Replacement> replacements,
        @JsonPropertyDescription("Ingrédients présents que l'analyse a oubliés") List<String> added,
        @JsonPropertyDescription("Ingrédients listés à tort, absents de l'assiette") List<String> removed,
        @JsonPropertyDescription("Corrections de quantités") List<PortionChange> portions,
        @JsonPropertyDescription("Toute autre précision utile (cuisson, sauce, taille de l'assiette...), sinon chaîne vide") String otherInstructions) {

    public record Replacement(
            @JsonPropertyDescription("Ce que l'analyse avait identifié") String from,
            @JsonPropertyDescription("Ce que c'est réellement selon l'utilisateur") String to) {
    }

    public record PortionChange(
            @JsonPropertyDescription("Ingrédient concerné") String ingredient,
            @JsonPropertyDescription("Nouvelle quantité en grammes si l'utilisateur la donne, sinon 0") double grams,
            @JsonPropertyDescription("Précision en langage naturel (ex. 'deux fois plus', 'une demi-portion')") String description) {
    }

    /** Constructeur compact : listes jamais nulles, même si le modèle en omet une. */
    public CorrectionIntent {
        replacements = replacements == null ? List.of() : replacements;
        added = added == null ? List.of() : added;
        removed = removed == null ? List.of() : removed;
        portions = portions == null ? List.of() : portions;
    }

    /** Lignes de contraintes à respecter, en langage naturel, pour les prompts suivants. */
    public List<String> asConstraints() {
        var lines = new java.util.ArrayList<String>();
        if (dishName != null && !dishName.isBlank()) {
            lines.add("Le plat est : " + dishName);
        }
        replacements().forEach(r -> lines.add("Ce n'est pas « " + r.from() + " » mais « " + r.to() + " »"));
        added().forEach(a -> lines.add("L'assiette contient aussi : " + a));
        removed().forEach(r -> lines.add("L'assiette ne contient PAS : " + r));
        portions().forEach(p -> lines.add("Quantité de " + p.ingredient() + " : "
                + (p.grams() > 0 ? Math.round(p.grams()) + " g" : "") + (p.description() == null ? "" : " " + p.description())));
        if (otherInstructions != null && !otherInstructions.isBlank()) {
            lines.add(otherInstructions);
        }
        return lines;
    }
}
