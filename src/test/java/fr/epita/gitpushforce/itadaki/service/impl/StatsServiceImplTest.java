package fr.epita.gitpushforce.itadaki.service.impl;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.epita.gitpushforce.itadaki.dto.NutritionTargets;
import fr.epita.gitpushforce.itadaki.mapper.AnalysisMapper;
import fr.epita.gitpushforce.itadaki.model.Analysis;
import fr.epita.gitpushforce.itadaki.model.Meal;
import fr.epita.gitpushforce.itadaki.model.Nutrients;
import fr.epita.gitpushforce.itadaki.model.enums.MealType;
import fr.epita.gitpushforce.itadaki.repository.MealRepository;
import fr.epita.gitpushforce.itadaki.service.ProfileService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class StatsServiceImplTest {

    private final MealRepository repo = mock(MealRepository.class);
    private final ProfileService profiles = mock(ProfileService.class);
    private final StatsServiceImpl stats = new StatsServiceImpl(repo, profiles, mock(AnalysisMapper.class));

    @BeforeEach
    void targets() {
        when(profiles.targets()).thenReturn(new NutritionTargets(1500, 2000, 2000, 125, 225, 67, 28, false));
    }

    private static Meal meal(LocalDateTime at, MealType type, String dish, Nutrients totals, int score) {
        var m = new Meal();
        m.setEatenAt(at);
        m.setMealType(type);
        var a = new Analysis();
        a.setDishName(dish);
        a.setTotals(totals);
        a.setHealthScore(score);
        m.setCurrentAnalysis(a);
        m.getAnalyses().add(a);
        return m;
    }

    private static Meal withoutAnalysis(LocalDate day) {
        var m = new Meal();
        m.setEatenAt(day.atTime(16, 0));
        m.setMealType(MealType.SNACK);
        return m;
    }

    private void repoReturns(Meal... meals) {
        when(repo.findByEatenAtBetweenOrderByEatenAtAsc(any(), any())).thenReturn(List.of(meals));
    }

    @Test
    void dailySumsTheMealsAndComparesToTheTarget() {
        var day = LocalDate.of(2026, 12, 9);
        repoReturns(
                meal(day.atTime(12, 0), MealType.LUNCH, "Kebab", new Nutrients(600, 30, 60, 25, 5), 80),
                meal(day.atTime(20, 0), MealType.DINNER, "Pâtes", new Nutrients(700, 25, 100, 15, 6), 60),
                withoutAnalysis(day)); 

        var d = stats.daily(day);

        assertThat(d.totals().kcal()).isEqualTo(1300);
        assertThat(d.kcalRemaining()).isEqualTo(700);
        assertThat(d.kcalProgressPct()).isEqualTo(65);
        assertThat(d.mealCount()).isEqualTo(2);
        assertThat(d.averageHealthScore()).isEqualTo(70);
    }

    @Test
    void dailyWithNoMealHasNoAverageScore() {
        repoReturns();
        var d = stats.daily(LocalDate.of(2026, 12, 9));
        assertThat(d.totals()).isEqualTo(Nutrients.ZERO);
        assertThat(d.averageHealthScore()).isNull();
        assertThat(d.kcalRemaining()).isEqualTo(2000);
    }

    @Test
    void trendHasOnePointPerDayEvenWhenNothingWasEaten() {
        var from = LocalDate.of(2026, 12, 1);
        repoReturns(
                meal(from.atTime(12, 0), MealType.LUNCH, "Riz", new Nutrients(500, 10, 90, 5, 3), 70),
                meal(from.plusDays(2).atTime(12, 0), MealType.LUNCH, "Poulet", new Nutrients(800, 60, 20, 30, 2), 50));

        var t = stats.trend(from, from.plusDays(2));

        assertThat(t.targetKcal()).isEqualTo(2000);
        assertThat(t.days()).hasSize(3);
        assertThat(t.days().get(0).totals().kcal()).isEqualTo(500);
        assertThat(t.days().get(1).mealCount()).isZero();
        assertThat(t.days().get(1).averageHealthScore()).isNull();
        assertThat(t.days().get(2).averageHealthScore()).isEqualTo(50);
    }

    @Test
    void summaryComputesStreakTargetDaysTopDishesAndMacroSplit() {
        var today = LocalDate.now();
        var corrected = meal(today.atTime(12, 0), MealType.LUNCH, "Kebab", new Nutrients(1000, 25, 50, 11.1, 4), 70);
        corrected.getAnalyses().add(new Analysis()); // une 2e tentative : repas « corrigé »
        repoReturns(
                meal(today.minusDays(1).atTime(12, 0), MealType.LUNCH, "Kebab", new Nutrients(2000, 25, 50, 11.1, 4), 60),
                corrected,
                meal(today.minusDays(1).atTime(20, 0), MealType.DINNER, "Salade", new Nutrients(0, 0, 0, 0, 0), 90));

        var s = stats.summary(today.minusDays(6), today);

        assertThat(s.loggedDays()).isEqualTo(2);
        assertThat(s.totalMeals()).isEqualTo(3);
        assertThat(s.currentStreak()).isEqualTo(2);
        assertThat(s.daysWithinTarget()).isEqualTo(1); // hier : 2000 kcal ; aujourd'hui : 1000 kcal
        assertThat(s.correctedMeals()).isEqualTo(1);
        assertThat(s.topDishes().getFirst().dishName()).isEqualTo("Kebab");
        assertThat(s.topDishes().getFirst().count()).isEqualTo(2);
        assertThat(s.mealsByType()).containsEntry("LUNCH", 2).containsEntry("DINNER", 1);
        assertThat(s.averagePerLoggedDay().kcal()).isEqualTo(1500);
    }

    @Test
    void streakBreaksWhenADayIsMissing() {
        var today = LocalDate.now();
        repoReturns(
                meal(today.atTime(12, 0), MealType.LUNCH, "A", new Nutrients(500, 1, 1, 1, 1), 50),
                meal(today.minusDays(2).atTime(12, 0), MealType.LUNCH, "B", new Nutrients(500, 1, 1, 1, 1), 50));
        assertThat(stats.summary(today.minusDays(6), today).currentStreak()).isEqualTo(1);
    }

    @Test
    void streakStillCountsWhenTodayIsNotLoggedYet() {
        var today = LocalDate.now();
        repoReturns(
                meal(today.minusDays(1).atTime(12, 0), MealType.LUNCH, "A", new Nutrients(500, 1, 1, 1, 1), 50),
                meal(today.minusDays(2).atTime(12, 0), MealType.LUNCH, "B", new Nutrients(500, 1, 1, 1, 1), 50));
        assertThat(stats.summary(today.minusDays(6), today).currentStreak()).isEqualTo(2);
    }

    @Test
    void summaryOfAnEmptyPeriodIsZeroEverywhere() {
        repoReturns();
        var s = stats.summary(LocalDate.now().minusDays(6), LocalDate.now());
        assertThat(s.loggedDays()).isZero();
        assertThat(s.averagePerLoggedDay()).isEqualTo(Nutrients.ZERO);
        assertThat(s.currentStreak()).isZero();
        assertThat(s.topDishes()).isEmpty();
        assertThat(s.averageHealthScore()).isNull();
    }

    @Test
    void daysBetweenIsInclusive() {
        assertThat(fr.epita.gitpushforce.itadaki.service.StatsService.daysBetween(
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 7))).isEqualTo(7);
    }
}
