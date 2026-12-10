package fr.epita.gitpushforce.itadaki.dto;

import fr.epita.gitpushforce.itadaki.model.FoodReference;
import fr.epita.gitpushforce.itadaki.model.enums.FoodSource;

/** Vue API d'un aliment de référence (valeurs pour 100 g). */
public record FoodDto(
        String code,
        String name,
        String brands,
        String category,
        FoodSource source,
        double kcal100g,
        double proteins100g,
        double carbs100g,
        double fat100g,
        String nutriscoreGrade,
        Double servingGrams) {

    public static FoodDto of(FoodReference f) {
        return new FoodDto(f.getCode(), f.getName(), f.getBrands(), f.getCategory(), f.getSource(),
                f.getKcal100g(), f.getProteins100g(), f.getCarbs100g(), f.getFat100g(), f.getNutriscoreGrade(),
                f.getServingGrams());
    }
}
