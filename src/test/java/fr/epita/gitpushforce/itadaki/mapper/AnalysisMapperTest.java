package fr.epita.gitpushforce.itadaki.mapper;

import java.time.Instant;
import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

import fr.epita.gitpushforce.itadaki.component.MealScoreCalculator;
import fr.epita.gitpushforce.itadaki.model.Analysis;
import fr.epita.gitpushforce.itadaki.model.AnalysisItem;
import fr.epita.gitpushforce.itadaki.model.Meal;
import fr.epita.gitpushforce.itadaki.model.Nutrients;
import fr.epita.gitpushforce.itadaki.model.UserProfile;
import fr.epita.gitpushforce.itadaki.model.enums.AnalysisTrigger;
import fr.epita.gitpushforce.itadaki.model.enums.ItemSource;
import fr.epita.gitpushforce.itadaki.model.enums.MealType;
import fr.epita.gitpushforce.itadaki.service.impl.ProfileServiceImpl;

import static org.assertj.core.api.Assertions.assertThat;

class AnalysisMapperTest {

    private final AnalysisMapper mapper = new AnalysisMapper(new MealScoreCalculator());
    private final fr.epita.gitpushforce.itadaki.dto.NutritionTargets targets = ProfileServiceImpl.targets(new UserProfile());

    private static AnalysisItem item(long id, String name, double grams, double kcal) {
        var i = new AnalysisItem();
        i.setId(id);
        i.setName(name);
        i.setGrams(grams);
        i.setNutrients(new Nutrients(kcal, 10, 20, 5, 2));
        i.setSource(ItemSource.GENERIC);
        i.setFoodCode("gen-" + name);
        return i;
    }

    private static Analysis attempt(long id, String dish, double kcal, AnalysisItem... items) {
        var a = new Analysis();
        a.setId(id);
        a.setTrigger(AnalysisTrigger.INITIAL);
        a.setDishName(dish);
        a.setTotals(new Nutrients(kcal, 10, 20, 5, 2));
        a.setTotalGrams(200);
        a.setCreatedAt(Instant.parse("2026-12-09T12:00:00Z"));
        a.setAiModel("gemma4");
        a.setDurationMs(1500L);
        a.setPromptTokens(300);
        a.setCompletionTokens(80);
        a.getAlternatives().add("Dürüm");
        a.getWarnings().add("Total élevé");
        for (var i : items) {
            a.addItem(i);
        }
        return a;
    }

    private static Meal meal(Analysis... analyses) {
        var m = new Meal();
        m.setId(7L);
        m.setMealType(MealType.LUNCH);
        m.setEatenAt(LocalDateTime.of(2026, 12, 9, 12, 30));
        m.setCreatedAt(Instant.parse("2026-12-09T12:31:00Z"));
        m.setUserHint("libanais");
        for (var a : analyses) {
            m.addAnalysis(a);
        }
        return m;
    }

    @Test
    void photoUrlPointsToThePhotoEndpoint() {
        assertThat(AnalysisMapper.photoUrl(meal())).isEqualTo("/api/meals/7/photo");
    }

    @Test
    void summaryOfAMealStillBeingAnalysed() {
        var s = mapper.summary(meal());
        assertThat(s.dishName()).isEqualTo("Analyse en cours");
        assertThat(s.totals()).isEqualTo(Nutrients.ZERO);
        assertThat(s.healthGrade()).isNull();
        assertThat(s.attempts()).isZero();
        assertThat(s.corrected()).isFalse();
    }

    @Test
    void summaryUsesTheCurrentAttemptAndFlagsCorrectedMeals() {
        var first = attempt(1, "Burger", 600);
        var second = attempt(2, "Kebab", 550);
        second.setHealthScore(72);
        second.setHealthGrade("B");
        var m = meal(first, second);
        m.setCurrentAnalysis(second);

        var s = mapper.summary(m);

        assertThat(s.dishName()).isEqualTo("Kebab");
        assertThat(s.totals().kcal()).isEqualTo(550);
        assertThat(s.healthGrade()).isEqualTo("B");
        assertThat(s.healthScore()).isEqualTo(72);
        assertThat(s.attempts()).isEqualTo(2);
        assertThat(s.corrected()).isTrue();
        assertThat(s.photoUrl()).isEqualTo("/api/meals/7/photo");
    }

    @Test
    void detailListsEveryAttemptWithItsDiffAndTheCurrentFlag() {
        var first = attempt(1, "Burger", 600, item(100, "pain", 100, 250), item(101, "steak", 120, 350));
        var second = attempt(2, "Kebab", 550, item(102, "pain", 150, 375), item(103, "viande", 100, 175));
        second.setUserFeedback("c'est un kebab");
        second.setCorrectionUnderstood("Un kebab");
        var m = meal(first, second);
        m.setCurrentAnalysis(second);

        var detail = mapper.detail(m, targets);

        assertThat(detail.id()).isEqualTo(7);
        assertThat(detail.userHint()).isEqualTo("libanais");
        assertThat(detail.currentAnalysisId()).isEqualTo(2L);
        assertThat(detail.analyses()).hasSize(2);

        var v1 = detail.analyses().get(0);
        assertThat(v1.current()).isFalse();
        assertThat(v1.diffFromPrevious()).isNull();
        assertThat(v1.items()).extracting(i -> i.name()).containsExactly("pain", "steak");

        var v2 = detail.analyses().get(1);
        assertThat(v2.current()).isTrue();
        assertThat(v2.userFeedback()).isEqualTo("c'est un kebab");
        assertThat(v2.diffFromPrevious()).isNotNull();
        assertThat(v2.diffFromPrevious().added()).containsExactly("viande");
        assertThat(v2.diffFromPrevious().removed()).containsExactly("steak");
        assertThat(v2.diffFromPrevious().dishChanged()).isTrue();
        assertThat(v2.score().grade()).isIn("A", "B", "C", "D", "E");
        assertThat(v2.aiModel()).isEqualTo("gemma4");
        assertThat(v2.durationMs()).isEqualTo(1500L);
        assertThat(v2.promptTokens()).isEqualTo(300);
        assertThat(v2.alternatives()).containsExactly("Dürüm");
        assertThat(v2.warnings()).containsExactly("Total élevé");
        assertThat(v2.items().getFirst().foodCode()).isEqualTo("gen-pain");
    }

    @Test
    void detailOfAMealWithoutCurrentAttemptHasNoCurrentId() {
        var m = meal(attempt(1, "Burger", 600));
        var detail = mapper.detail(m, targets);
        assertThat(detail.currentAnalysisId()).isNull();
        assertThat(detail.analyses().getFirst().current()).isFalse();
    }
}
