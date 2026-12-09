package fr.epita.gitpushforce.itadaki.insight;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import fr.epita.gitpushforce.itadaki.common.Nutrients;
import fr.epita.gitpushforce.itadaki.insight.MealScoreCalculator.Ingredient;
import fr.epita.gitpushforce.itadaki.profile.ProfileService;
import fr.epita.gitpushforce.itadaki.profile.UserProfile;
import org.junit.jupiter.api.Test;

class MealScoreCalculatorTest {

    private final MealScoreCalculator calculator = new MealScoreCalculator();
    private final fr.epita.gitpushforce.itadaki.profile.NutritionTargets targets = ProfileService.targets(new UserProfile());

    @Test
    void balancedPlateScoresBetterThanFattyOne() {
        var balanced = calculator.score(new Nutrients(560, 40, 60, 15, 9),
                List.of(new Ingredient("blanc de poulet", 150), new Ingredient("brocoli", 150), new Ingredient("riz", 150)),
                targets);
        var fatty = calculator.score(new Nutrients(1100, 25, 90, 70, 2),
                List.of(new Ingredient("frites", 250), new Ingredient("burger", 250)), targets);
        assertThat(balanced.score()).isGreaterThan(fatty.score());
        assertThat(balanced.grade()).isIn("A", "B");
        assertThat(fatty.negatives()).isNotEmpty();
        assertThat(balanced.score()).isBetween(0, 100);
    }
}
