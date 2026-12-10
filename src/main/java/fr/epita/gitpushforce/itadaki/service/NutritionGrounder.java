package fr.epita.gitpushforce.itadaki.service;

import java.util.List;
import java.util.Map;

import fr.epita.gitpushforce.itadaki.dto.AiStats;
import fr.epita.gitpushforce.itadaki.model.FoodReference;

/**
 * Étape « ancrage nutritionnel » (tool calling) : pour chaque ingrédient vu sur la photo, le modèle appelle
 * l'outil {@code searchFoods} puis choisit l'aliment de référence le plus adapté (Open Food Facts ou générique).
 * Les valeurs nutritionnelles viennent donc d'une base, pas de l'imagination du modèle.
 */
public interface NutritionGrounder {

    record Match(String ingredient, String foodCode) {
    }

    record Result(Map<String, FoodReference> byIngredient, AiStats stats) {
    }

    /**
     * @param ingredients noms des ingrédients à ancrer
     * @param known       ingrédient normalisé → code déjà choisi à la tentative précédente (réutilisé sans IA)
     */
    Result ground(String dish, List<String> ingredients, Map<String, String> known);
}
