package fr.epita.gitpushforce.itadaki.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.Test;

class NutrientsTest {

    @Test
    void forGramsScalesPer100gValues() {
        // Riz blanc cuit : 130 kcal, 2.7 P, 28 G, 0.3 L, 0.4 fibres pour 100 g
        var n = Nutrients.forGrams(150, 130, 2.7, 28, 0.3, 0.4);
        assertThat(n.kcal()).isCloseTo(195, within(0.01));
        assertThat(n.carbs()).isCloseTo(42, within(0.01));
    }

    @Test
    void plusAndMinusAreInverse() {
        var a = new Nutrients(500, 30, 50, 20, 5);
        var b = new Nutrients(120, 10, 5, 7, 1);
        assertThat(a.plus(b).minus(b).rounded()).isEqualTo(a.rounded());
    }

    @Test
    void atwaterMatchesMacros() {
        var n = new Nutrients(0, 10, 20, 10, 0);
        assertThat(n.atwaterKcal()).isCloseTo(4 * 10 + 4 * 20 + 9 * 10, within(1.0));
    }
}
