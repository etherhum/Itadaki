package fr.epita.gitpushforce.itadaki.tracking;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

import fr.epita.gitpushforce.itadaki.analysis.Analysis;
import fr.epita.gitpushforce.itadaki.analysis.AnalysisMapper;
import fr.epita.gitpushforce.itadaki.analysis.Meal;
import fr.epita.gitpushforce.itadaki.analysis.MealRepository;
import fr.epita.gitpushforce.itadaki.common.Nutrients;
import fr.epita.gitpushforce.itadaki.profile.ProfileService;
import fr.epita.gitpushforce.itadaki.tracking.StatsDtos.DailySummary;
import fr.epita.gitpushforce.itadaki.tracking.StatsDtos.DayPoint;
import fr.epita.gitpushforce.itadaki.tracking.StatsDtos.PeriodSummary;
import fr.epita.gitpushforce.itadaki.tracking.StatsDtos.TopDish;
import fr.epita.gitpushforce.itadaki.tracking.StatsDtos.Trend;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Agrégats de consommation, calculés sur la tentative retenue de chaque repas. */
@RequiredArgsConstructor
@Service
@Transactional(readOnly = true)
public class StatsService {

    private final MealRepository meals;
    private final ProfileService profiles;
    private final AnalysisMapper mapper;

    public DailySummary daily(LocalDate date) {
        List<Meal> dayMeals = mealsBetween(date, date);
        Nutrients totals = sum(dayMeals);
        var targets = profiles.targets();
        return new DailySummary(date, totals, targets, Math.round(targets.kcal() - totals.kcal()),
                (int) Math.round(totals.kcal() * 100 / Math.max(1, targets.kcal())), dayMeals.size(),
                averageScore(dayMeals), dayMeals.stream().map(mapper::summary).toList());
    }

    public Trend trend(LocalDate from, LocalDate to) {
        Map<LocalDate, List<Meal>> byDay = byDay(mealsBetween(from, to));
        List<DayPoint> points = new ArrayList<>();
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            List<Meal> list = byDay.getOrDefault(d, List.of());
            points.add(new DayPoint(d, sum(list), list.size(), averageScore(list)));
        }
        return new Trend(from, to, profiles.targets().kcal(), points);
    }

    public PeriodSummary summary(LocalDate from, LocalDate to) {
        List<Meal> list = mealsBetween(from, to);
        Map<LocalDate, List<Meal>> byDay = byDay(list);
        int logged = byDay.size();
        Nutrients total = sum(list);
        Nutrients avg = logged == 0 ? Nutrients.ZERO : total.scale(1.0 / logged);
        double energy = Math.max(1, total.atwaterKcal());
        Map<String, Integer> split = new LinkedHashMap<>();
        split.put("proteins", (int) Math.round(4 * total.proteins() * 100 / energy));
        split.put("carbs", (int) Math.round(4 * total.carbs() * 100 / energy));
        split.put("fat", (int) Math.round(9 * total.fat() * 100 / energy));

        int target = profiles.targets().kcal();
        int within = (int) byDay.values().stream().map(StatsService::sum)
                .filter(n -> Math.abs(n.kcal() - target) <= target * 0.1).count();

        LocalDate day = byDay.containsKey(LocalDate.now()) ? LocalDate.now() : LocalDate.now().minusDays(1);
        int streak = 0;
        while (byDay.containsKey(day)) {
            streak++;
            day = day.minusDays(1);
        }

        List<TopDish> top = list.stream().filter(m -> m.getCurrentAnalysis() != null)
                .collect(Collectors.groupingBy(m -> m.getCurrentAnalysis().getDishName()))
                .entrySet().stream()
                .map(e -> new TopDish(e.getKey(), e.getValue().size(),
                        Math.round(e.getValue().stream().mapToDouble(m -> m.getCurrentAnalysis().getTotals().kcal()).average().orElse(0))))
                .sorted(Comparator.comparingInt(TopDish::count).reversed().thenComparing(TopDish::dishName))
                .limit(5).toList();

        Map<String, Integer> byType = new LinkedHashMap<>();
        list.forEach(m -> byType.merge(m.getMealType().name(), 1, Integer::sum));
        int corrected = (int) list.stream().filter(m -> m.getAnalyses().size() > 1).count();

        return new PeriodSummary(from, to, logged, list.size(), avg, split, within, streak, averageScore(list), top,
                byType, corrected);
    }

    /** Version compacte des repas d'une période, pour les prompts et les outils IA. */
    public List<StatsDtos.MealBrief> mealBriefs(LocalDate from, LocalDate to) {
        return mealsBetween(from, to).stream().map(m -> {
            Analysis a = m.getCurrentAnalysis();
            return new StatsDtos.MealBrief(m.getEatenAt().toString(), m.getMealType().name(), a.getDishName(),
                    a.getTotals(), a.getHealthScore(), a.getItems().stream().map(i -> i.getName()).toList());
        }).toList();
    }

    /** Repas d'une période avec leur tentative retenue. */
    public List<Meal> mealsBetween(LocalDate from, LocalDate to) {
        return meals.findByEatenAtBetweenOrderByEatenAtAsc(from.atStartOfDay(), to.plusDays(1).atStartOfDay())
                .stream().filter(m -> m.getCurrentAnalysis() != null).toList();
    }

    public static long daysBetween(LocalDate from, LocalDate to) {
        return ChronoUnit.DAYS.between(from, to) + 1;
    }

    private static Map<LocalDate, List<Meal>> byDay(List<Meal> list) {
        return list.stream().collect(Collectors.groupingBy(m -> m.getEatenAt().toLocalDate(), TreeMap::new, Collectors.toList()));
    }

    private static Nutrients sum(List<Meal> list) {
        return list.stream().map(Meal::getCurrentAnalysis).map(Analysis::getTotals)
                .reduce(Nutrients.ZERO, Nutrients::plus).rounded();
    }

    private static Integer averageScore(List<Meal> list) {
        return list.isEmpty() ? null
                : (int) Math.round(list.stream().mapToInt(m -> m.getCurrentAnalysis().getHealthScore()).average().orElse(0));
    }
}
