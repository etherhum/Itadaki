package fr.epita.gitpushforce.itadaki.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import fr.epita.gitpushforce.itadaki.model.enums.FoodSource;
import fr.epita.gitpushforce.itadaki.util.TextNormalizer;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Aliment de référence (valeurs pour 100 g), issu d'Open Food Facts ou de la table des aliments génériques. */
@Entity
@Table(name = "food_reference", indexes = {
        @Index(name = "idx_food_normalized_name", columnList = "normalizedName"),
        @Index(name = "idx_food_source", columnList = "source") })
@Getter
@Setter
@NoArgsConstructor
public class FoodReference {

    /** Code-barres pour Open Food Facts, « gen-… » pour les aliments génériques. */
    @Id
    @Column(length = 64)
    private String code;

    @Column(nullable = false, length = 500)
    private String name;

    /** Nom sans accents ni majuscules : c'est sur lui que porte la recherche. */
    @Column(nullable = false, length = 500)
    private String normalizedName;

    @Column(length = 500)
    private String brands;

    @Column(length = 255)
    private String category;

    private double kcal100g;
    private double proteins100g;
    private double carbs100g;
    private double fat100g;
    private Double fiber100g;

    @Column(length = 1)
    private String nutriscoreGrade;

    /** Portion indiquée sur le paquet, en grammes. */
    private Double servingGrams;

    /** Popularité dans Open Food Facts : départage les résultats de recherche. */
    private int scans;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private FoodSource source;

    /** Vignette du produit : null = pas encore cherchée, "" = aucune image. */
    @Column(length = 512)
    private String imageUrl;

    public void setName(String name) {
        this.name = name;
        this.normalizedName = TextNormalizer.normalize(name);
    }

    /** Valeurs nutritionnelles pour une portion de {@code grams} grammes. */
    public Nutrients forGrams(double grams) {
        return Nutrients.forGrams(grams, kcal100g, proteins100g, carbs100g, fat100g, fiber100g == null ? 0 : fiber100g);
    }
}
