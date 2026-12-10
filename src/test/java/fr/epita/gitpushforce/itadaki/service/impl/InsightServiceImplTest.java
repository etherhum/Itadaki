package fr.epita.gitpushforce.itadaki.service.impl;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;

import fr.epita.gitpushforce.itadaki.dto.NutritionTargets;
import fr.epita.gitpushforce.itadaki.dto.ProfileDto;
import fr.epita.gitpushforce.itadaki.dto.StatsDtos.MealBrief;
import fr.epita.gitpushforce.itadaki.dto.StatsDtos.PeriodSummary;
import fr.epita.gitpushforce.itadaki.exception.AiUnavailableException;
import fr.epita.gitpushforce.itadaki.model.Nutrients;
import fr.epita.gitpushforce.itadaki.model.enums.ActivityLevel;
import fr.epita.gitpushforce.itadaki.model.enums.Goal;
import fr.epita.gitpushforce.itadaki.model.enums.Sex;
import fr.epita.gitpushforce.itadaki.service.ProfileService;
import fr.epita.gitpushforce.itadaki.service.StatsService;
import fr.epita.gitpushforce.itadaki.support.FakeChatModel;

import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class InsightServiceImplTest {

    private static final String INSIGHTS = """
            {"summary":"Bonne semaine, 1 900 kcal en moyenne.","strengths":["Régularité"],
             "tips":[{"title":"Plus de légumes","advice":"Ajoutez une portion de légumes au dîner.","category":"LEGUMES"}]}""";

    private final StatsService stats = mock(StatsService.class);
    private final ProfileService profiles = mock(ProfileService.class);

    @BeforeEach
    void setUp() {
        var targets = new NutritionTargets(1500, 2000, 2000, 125, 225, 67, 28, false);
        when(profiles.get()).thenReturn(new ProfileDto("Paul", Sex.MALE, 30, 180, 75, ActivityLevel.LIGHT, Goal.MAINTAIN,
                null, 25, 45, 30, targets));
        when(stats.summary(any(), any())).thenReturn(new PeriodSummary(LocalDate.now().minusDays(6), LocalDate.now(), 2, 3,
                new Nutrients(1900, 90, 230, 60, 20), Map.of("proteins", 20), 1, 2, 70, List.of(), Map.of(), 0));
    }

    private InsightServiceImpl service(FakeChatModel model) {
        return new InsightServiceImpl(ChatClient.builder(model).build(), stats, profiles, JsonMapper.builder().build());
    }

    private void meals(String... dishes) {
        when(stats.mealBriefs(any(), any())).thenReturn(java.util.Arrays.stream(dishes)
                .map(d -> new MealBrief("2026-12-09T12:00", "LUNCH", d, new Nutrients(600, 30, 60, 20, 5), 70, List.of("riz")))
                .toList());
    }

    @Test
    void theRealDataIsGivenToTheModelAndTheAnswerIsStructured() {
        meals("Kebab", "Salade");
        var model = FakeChatModel.replying(INSIGHTS);

        var response = service(model).insights(7, false);

        assertThat(response.mealCount()).isEqualTo(2);
        assertThat(response.to()).isEqualTo(LocalDate.now());
        assertThat(response.from()).isEqualTo(LocalDate.now().minusDays(6));
        assertThat(response.insights().summary()).contains("Bonne semaine");
        assertThat(response.insights().tips()).singleElement().satisfies(t -> {
            assertThat(t.title()).isEqualTo("Plus de légumes");
            assertThat(t.category()).isEqualTo("LEGUMES");
        });
        assertThat(model.lastUserText()).contains("7 derniers jours").contains("Kebab").contains("Salade")
                .contains("\"displayName\":\"Paul\"");
    }

    @Test
    void withoutAnyMealTheModelIsToldSo() {
        meals();
        var model = FakeChatModel.replying(INSIGHTS);

        var response = service(model).insights(7, false);

        assertThat(response.mealCount()).isZero();
        assertThat(model.lastUserText()).contains("Aucun repas enregistré.");
    }

    @Test
    void theAnswerIsCachedWhileTheDataDoesNotChange() {
        meals("Kebab");
        var model = FakeChatModel.replying(INSIGHTS);
        var service = service(model);

        var first = service.insights(7, false);
        var second = service.insights(7, false);

        assertThat(second).isSameAs(first);
        assertThat(model.prompts).hasSize(1); // un seul appel IA
    }

    @Test
    void refreshForcesANewGeneration() {
        meals("Kebab");
        var model = FakeChatModel.replying(INSIGHTS);
        var service = service(model);

        service.insights(7, false);
        service.insights(7, true);

        assertThat(model.prompts).hasSize(2);
    }

    @Test
    void newMealsInvalidateTheCache() {
        var model = FakeChatModel.replying(INSIGHTS);
        var service = service(model);

        meals("Kebab");
        service.insights(7, false);
        meals("Kebab", "Pizza");
        service.insights(7, false);

        assertThat(model.prompts).hasSize(2);
    }

    @Test
    void aFailingModelBecomesAnAiUnavailableException() {
        meals("Kebab");
        var model = FakeChatModel.replying(new IllegalStateException("Ollama arrêté"));

        assertThatThrownBy(() -> service(model).insights(7, false)).isInstanceOf(AiUnavailableException.class)
                .hasMessageContaining("Génération des conseils impossible").hasMessageContaining("Ollama arrêté");
    }
}
