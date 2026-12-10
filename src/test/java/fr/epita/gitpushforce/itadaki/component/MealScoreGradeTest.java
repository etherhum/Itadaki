package fr.epita.gitpushforce.itadaki.component;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import fr.epita.gitpushforce.itadaki.component.MealScoreCalculator.Ingredient;
import fr.epita.gitpushforce.itadaki.model.Nutrients;
import fr.epita.gitpushforce.itadaki.model.UserProfile;
import fr.epita.gitpushforce.itadaki.service.impl.ProfileServiceImpl;

import static org.assertj.core.api.Assertions.assertThat;

class MealScoreGradeTest {

    private final MealScoreCalculator calculator = new MealScoreCalculator();
    private final fr.epita.gitpushforce.itadaki.dto.NutritionTargets targets = ProfileServiceImpl.targets(new UserProfile());

    @ParameterizedTest
    @CsvSource({ "100,A", "80,A", "79,B", "65,B", "64,C", "50,C", "49,D", "35,D", "34,E", "0,E" })
    void gradeBoundaries(int score, String grade) {
        assertThat(MealScoreCalculator.grade(score)).isEqualTo(grade);
    }

    @Test
    void vegetablesImproveTheScoreAndAreExplained() {
        var totals = new Nutrients(500, 30, 55, 15, 8);
        var without = calculator.score(totals, List.of(new Ingredient("pâtes", 250)), targets);
        var with = calculator.score(totals, List.of(new Ingredient("pâtes", 150), new Ingredient("brocoli", 200)), targets);

        assertThat(with.score()).isGreaterThan(without.score());
        assertThat(with.positives()).anyMatch(p -> p.contains("légumes"));
        assertThat(without.negatives()).anyMatch(n -> n.contains("légumes"));
    }

    @Test
    void oversizedMealIsPenalised() {
        var normal = calculator.score(new Nutrients(650, 35, 70, 20, 9), List.of(new Ingredient("riz", 200)), targets);
        var huge = calculator.score(new Nutrients(1900, 35, 70, 20, 9), List.of(new Ingredient("riz", 200)), targets);
        assertThat(huge.score()).isLessThan(normal.score());
        assertThat(huge.negatives()).anyMatch(n -> n.contains("copieux"));
    }

    @Test
    void scoreAlwaysStaysBetween0And100() {
        var worst = calculator.score(new Nutrients(3000, 1, 10, 200, 0), List.of(), targets);
        var best = calculator.score(new Nutrients(600, 40, 50, 12, 20),
                List.of(new Ingredient("salade", 300), new Ingredient("lentilles", 200)), targets);
        assertThat(worst.score()).isBetween(0, 100);
        assertThat(best.score()).isBetween(0, 100);
        assertThat(best.score()).isGreaterThan(worst.score());
    }

    @Test
    void zeroKcalDoesNotDivideByZero() {
        var s = calculator.score(Nutrients.ZERO, List.of(), targets);
        assertThat(s.score()).isBetween(0, 100);
    }
}
