package fr.epita.gitpushforce.itadaki.mapper;

import org.junit.jupiter.api.Test;

import fr.epita.gitpushforce.itadaki.model.Analysis;
import fr.epita.gitpushforce.itadaki.model.AnalysisItem;
import fr.epita.gitpushforce.itadaki.model.Nutrients;

import static org.assertj.core.api.Assertions.assertThat;

class AnalysisMapperDiffTest {

    private static AnalysisItem item(String name, double grams, double kcal) {
        var i = new AnalysisItem();
        i.setName(name);
        i.setGrams(grams);
        i.setNutrients(new Nutrients(kcal, 0, 0, 0, 0));
        return i;
    }

    private static Analysis analysis(int attempt, String dish, double totalKcal, AnalysisItem... items) {
        var a = new Analysis();
        a.setAttemptNumber(attempt);
        a.setDishName(dish);
        a.setTotals(new Nutrients(totalKcal, 0, 0, 0, 0));
        for (var i : items) {
            a.addItem(i);
        }
        return a;
    }

    @Test
    void reportsAddedRemovedAndChangedIngredients() {
        var first = analysis(1, "Burger", 550, item("pain burger", 100, 250), item("steak haché", 120, 300));
        var second = analysis(2, "Kebab", 475, item("Pain burger", 150, 375), item("viande kebab", 100, 100));

        var diff = AnalysisMapper.diff(first, second);

        assertThat(diff.fromAttempt()).isEqualTo(1);
        assertThat(diff.toAttempt()).isEqualTo(2);
        assertThat(diff.added()).containsExactly("viande kebab");
        assertThat(diff.removed()).containsExactly("steak haché");
        assertThat(diff.changed()).singleElement().satisfies(c -> {
            assertThat(c.gramsBefore()).isEqualTo(100);
            assertThat(c.gramsAfter()).isEqualTo(150);
            assertThat(c.kcalAfter() - c.kcalBefore()).isEqualTo(125);
        });
        assertThat(diff.dishChanged()).isTrue();
        assertThat(diff.delta().kcal()).isEqualTo(-75);
    }

    @Test
    void identicalAnalysesHaveNoDifference() {
        var a = analysis(1, "Salade", 120, item("salade", 100, 20));
        var b = analysis(2, "salade", 120, item("Salade", 100, 20));

        var diff = AnalysisMapper.diff(a, b);

        assertThat(diff.added()).isEmpty();
        assertThat(diff.removed()).isEmpty();
        assertThat(diff.changed()).isEmpty();
        assertThat(diff.dishChanged()).isFalse(); // même nom une fois normalisé (casse)
        assertThat(diff.delta().kcal()).isZero();
    }

    @Test
    void changeBelowOneGramAndOneKcalIsIgnored() {
        var a = analysis(1, "Riz", 130, item("riz", 100, 130));
        var b = analysis(2, "Riz", 130, item("riz", 100.4, 130.4));
        assertThat(AnalysisMapper.diff(a, b).changed()).isEmpty();
    }
}
