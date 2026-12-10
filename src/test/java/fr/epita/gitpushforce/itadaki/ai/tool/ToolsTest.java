package fr.epita.gitpushforce.itadaki.ai.tool;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

import fr.epita.gitpushforce.itadaki.model.FoodReference;
import fr.epita.gitpushforce.itadaki.model.enums.FoodSource;
import fr.epita.gitpushforce.itadaki.service.FoodSearchService;
import fr.epita.gitpushforce.itadaki.service.ProfileService;
import fr.epita.gitpushforce.itadaki.service.StatsService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ToolsTest {

    private final FoodSearchService search = mock(FoodSearchService.class);
    private final StatsService stats = mock(StatsService.class);
    private final ProfileService profiles = mock(ProfileService.class);

    private static FoodReference food(String code, String name) {
        var f = new FoodReference();
        f.setCode(code);
        f.setName(name);
        f.setBrands("Marque");
        f.setSource(FoodSource.GENERIC);
        f.setKcal100g(130);
        f.setProteins100g(2.7);
        f.setCarbs100g(28);
        f.setFat100g(0.3);
        return f;
    }

    // --- FoodTools.searchFoods ---

    @Test
    void searchFoodsAnswersEveryTermWithUpToFiveCandidates() {
        when(search.search("riz cuit", 5)).thenReturn(List.of(food("gen-riz", "Riz blanc cuit")));
        when(search.search("licorne", 5)).thenReturn(List.of());

        var result = new FoodTools(search).searchFoods(List.of("riz cuit", "licorne"));

        assertThat(result).containsOnlyKeys("riz cuit", "licorne");
        assertThat(result.get("riz cuit")).singleElement().satisfies(c -> {
            assertThat(c.code()).isEqualTo("gen-riz");
            assertThat(c.source()).isEqualTo("GENERIC");
            assertThat(c.kcal100g()).isEqualTo(130);
            assertThat(c.brand()).isEqualTo("Marque");
        });
        assertThat(result.get("licorne")).isEmpty();
    }

    @Test
    void searchFoodsToleratesANullList() {
        assertThat(new FoodTools(search).searchFoods(null)).isEmpty();
        verify(search, never()).search(any(), org.mockito.ArgumentMatchers.anyInt());
    }

    // --- HistoryTools ---

    @Test
    void dailySummaryParsesTheDateGivenByTheModel() {
        new HistoryTools(stats, profiles).getDailySummary(" 2026-12-09 ");
        verify(stats).daily(LocalDate.of(2026, 12, 9));
    }

    @Test
    void badDatesFromTheModelAreRejected() {
        assertThatThrownBy(() -> new HistoryTools(stats, profiles).getDailySummary("hier"))
                .isInstanceOf(java.time.format.DateTimeParseException.class);
    }

    @Test
    void mealsBetweenKeepsShortPeriodsAsIs() {
        new HistoryTools(stats, profiles).getMealsBetween("2026-12-01", "2026-12-09");
        verify(stats).mealBriefs(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 9));
    }

    @Test
    void mealsBetweenIsCappedAt31Days() {
        new HistoryTools(stats, profiles).getMealsBetween("2026-01-01", "2026-12-09");
        verify(stats).mealBriefs(LocalDate.of(2026, 12, 9).minusDays(30), LocalDate.of(2026, 12, 9));
    }

    @Test
    void profileToolReturnsTheProfileWithItsTargets() {
        new HistoryTools(stats, profiles).getProfileAndTargets();
        verify(profiles).get();
    }
}
