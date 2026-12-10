package fr.epita.gitpushforce.itadaki.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class NutrientsCalculationTest {

    @Test
    void forGramsScalesPer100gValues() {
        var n = Nutrients.forGrams(150, 200, 10, 20, 5, 2);
        assertThat(n).isEqualTo(new Nutrients(300, 15, 30, 7.5, 3));
    }

    @Test
    void forZeroGramsIsZero() {
        assertThat(Nutrients.forGrams(0, 350, 10, 70, 2, 3)).isEqualTo(Nutrients.ZERO);
    }

    @Test
    void plusAddsEveryField() {
        var sum = new Nutrients(100, 10, 20, 5, 1).plus(new Nutrients(50, 5, 5, 5, 1));
        assertThat(sum).isEqualTo(new Nutrients(150, 15, 25, 10, 2));
    }

    @Test
    void minusGivesTheDeltaBetweenTwoAttempts() {
        var delta = new Nutrients(300, 20, 40, 10, 3).minus(new Nutrients(500, 25, 60, 20, 2));
        assertThat(delta).isEqualTo(new Nutrients(-200, -5, -20, -10, 1));
    }

    @Test
    void scaleMultipliesEveryField() {
        assertThat(new Nutrients(100, 10, 20, 5, 2).scale(2)).isEqualTo(new Nutrients(200, 20, 40, 10, 4));
    }

    @Test
    void atwaterUsesFourFourNine() {
        // 4 × 10 + 4 × 20 + 9 × 5
        assertThat(new Nutrients(0, 10, 20, 5, 0).atwaterKcal()).isEqualTo(165.0);
    }

    @Test
    void roundedKeepsWholeKcalAndOneDecimalForMacros() {
        var r = new Nutrients(123.6, 10.26, 20.24, 5.55, 1.04).rounded();
        assertThat(r.kcal()).isEqualTo(124);
        assertThat(r.proteins()).isEqualTo(10.3);
        assertThat(r.carbs()).isEqualTo(20.2);
        assertThat(r.fiber()).isEqualTo(1.0);
    }

    @Test
    void zeroIsNeutralForPlus() {
        var n = new Nutrients(10, 1, 2, 3, 4);
        assertThat(n.plus(Nutrients.ZERO)).isEqualTo(n);
    }
}
