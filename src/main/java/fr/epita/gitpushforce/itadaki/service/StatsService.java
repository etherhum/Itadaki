package fr.epita.gitpushforce.itadaki.service;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

import fr.epita.gitpushforce.itadaki.dto.StatsDtos.DailySummary;
import fr.epita.gitpushforce.itadaki.dto.StatsDtos.PeriodSummary;
import fr.epita.gitpushforce.itadaki.dto.StatsDtos.Trend;
import fr.epita.gitpushforce.itadaki.dto.StatsDtos;
import fr.epita.gitpushforce.itadaki.model.Meal;

public interface StatsService {

    /** Nombre de jours d'une période, bornes comprises. */
    static long daysBetween(LocalDate from, LocalDate to) {
        return ChronoUnit.DAYS.between(from, to) + 1;
    }

    DailySummary daily(LocalDate date);

    Trend trend(LocalDate from, LocalDate to);

    PeriodSummary summary(LocalDate from, LocalDate to);

    /** Version compacte des repas d'une période, pour les prompts et les outils IA. */
    List<StatsDtos.MealBrief> mealBriefs(LocalDate from, LocalDate to);

    /** Repas d'une période avec leur tentative retenue. */
    List<Meal> mealsBetween(LocalDate from, LocalDate to);
}
