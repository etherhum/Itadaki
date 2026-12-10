package fr.epita.gitpushforce.itadaki.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class FoodReferenceTest {

    private static FoodReference food(Double fiber) {
        var f = new FoodReference();
        f.setName("Riz basmati cuit");
        f.setKcal100g(130);
        f.setProteins100g(2.7);
        f.setCarbs100g(28);
        f.setFat100g(0.3);
        f.setFiber100g(fiber);
        return f;
    }

    @Test
    void settingTheNameFillsTheNormalizedName() {
        var f = new FoodReference();
        f.setName("Crème fraîche épaisse");
        assertThat(f.getNormalizedName()).isEqualTo("creme fraiche epaisse");
    }

    @Test
    void forGramsScalesFromPer100g() {
        var n = food(0.4).forGrams(200);
        assertThat(n.kcal()).isEqualTo(260);
        assertThat(n.carbs()).isEqualTo(56.0);
        assertThat(n.fiber()).isEqualTo(0.8);
    }

    @Test
    void missingFiberCountsAsZero() {
        assertThat(food(null).forGrams(100).fiber()).isZero();
    }
}
