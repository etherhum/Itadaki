package fr.epita.gitpushforce.itadaki.mapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import fr.epita.gitpushforce.itadaki.component.MealScoreCalculator;
import fr.epita.gitpushforce.itadaki.dto.Dtos.AnalysisDiff;
import fr.epita.gitpushforce.itadaki.dto.Dtos.AnalysisView;
import fr.epita.gitpushforce.itadaki.dto.Dtos.ItemChange;
import fr.epita.gitpushforce.itadaki.dto.Dtos.ItemView;
import fr.epita.gitpushforce.itadaki.dto.Dtos.MealDetail;
import fr.epita.gitpushforce.itadaki.dto.Dtos.MealSummary;
import fr.epita.gitpushforce.itadaki.dto.NutritionTargets;
import fr.epita.gitpushforce.itadaki.model.Analysis;
import fr.epita.gitpushforce.itadaki.model.AnalysisItem;
import fr.epita.gitpushforce.itadaki.model.Meal;
import fr.epita.gitpushforce.itadaki.model.Nutrients;
import fr.epita.gitpushforce.itadaki.util.TextNormalizer;

import lombok.RequiredArgsConstructor;

/** Conversion entités → DTO, calcul des écarts entre tentatives. À appeler dans une transaction. */
@RequiredArgsConstructor
@Component
public class AnalysisMapper {

    private final MealScoreCalculator scorer;

    public static String photoUrl(Meal meal) {
        return "/api/meals/" + meal.getId() + "/photo";
    }

    public MealSummary summary(Meal meal) {
        Analysis a = meal.getCurrentAnalysis();
        return new MealSummary(meal.getId(), photoUrl(meal), meal.getMealType(), meal.getEatenAt(),
                a == null ? "Analyse en cours" : a.getDishName(),
                a == null ? Nutrients.ZERO : a.getTotals(),
                a == null ? null : a.getHealthGrade(),
                a == null ? 0 : a.getHealthScore(),
                meal.getAnalyses().size(),
                meal.getAnalyses().size() > 1);
    }

    public MealDetail detail(Meal meal, NutritionTargets targets) {
        Long currentId = meal.getCurrentAnalysis() == null ? null : meal.getCurrentAnalysis().getId();
        List<AnalysisView> views = new ArrayList<>();
        Analysis previous = null;
        for (Analysis a : meal.getAnalyses()) {
            views.add(view(a, a.getId().equals(currentId), previous == null ? null : diff(previous, a), targets));
            previous = a;
        }
        return new MealDetail(meal.getId(), photoUrl(meal), meal.getMealType(), meal.getEatenAt(), meal.getCreatedAt(),
                meal.getUserHint(), currentId, views);
    }

    AnalysisView view(Analysis a, boolean current, AnalysisDiff diff, NutritionTargets targets) {
        var items = a.getItems().stream().map(i -> new ItemView(i.getId(), i.getName(), i.getGrams(), i.getNutrients(),
                i.getSource(), i.getFoodCode(), i.getFoodName(), i.getConfidence(), i.getNote())).toList();
        var score = scorer.score(a.getTotals(), a.getItems().stream()
                .map(i -> new MealScoreCalculator.Ingredient(i.getName(), i.getGrams())).toList(), targets);
        return new AnalysisView(a.getId(), a.getAttemptNumber(), a.getTrigger(), current, a.getUserFeedback(),
                a.getCorrectionUnderstood(), a.getChangeSummary(), a.getDishName(), a.getDescription(), a.getCuisine(),
                a.getConfidence(), List.copyOf(a.getAlternatives()), a.getTotals(), a.getTotalGrams(), score,
                List.copyOf(a.getWarnings()), a.getAiModel(), a.getDurationMs(), a.getPromptTokens(),
                a.getCompletionTokens(), a.getCreatedAt(), items, diff);
    }

    public static AnalysisDiff diff(Analysis from, Analysis to) {
        Map<String, AnalysisItem> before = index(from.getItems());
        Map<String, AnalysisItem> after = index(to.getItems());
        List<String> added = after.entrySet().stream().filter(e -> !before.containsKey(e.getKey()))
                .map(e -> e.getValue().getName()).toList();
        List<String> removed = before.entrySet().stream().filter(e -> !after.containsKey(e.getKey()))
                .map(e -> e.getValue().getName()).toList();
        List<ItemChange> changed = after.entrySet().stream()
                .filter(e -> before.containsKey(e.getKey()))
                .map(e -> {
                    var b = before.get(e.getKey());
                    var n = e.getValue();
                    return new ItemChange(n.getName(), b.getGrams(), n.getGrams(), b.getNutrients().kcal(), n.getNutrients().kcal());
                })
                .filter(c -> Math.abs(c.gramsAfter() - c.gramsBefore()) >= 1 || Math.abs(c.kcalAfter() - c.kcalBefore()) >= 1)
                .toList();
        return new AnalysisDiff(from.getAttemptNumber(), to.getAttemptNumber(), from.getDishName(), to.getDishName(),
                !TextNormalizer.normalize(from.getDishName()).equals(TextNormalizer.normalize(to.getDishName())),
                added, removed, changed, to.getTotals().minus(from.getTotals()));
    }

    private static Map<String, AnalysisItem> index(List<AnalysisItem> items) {
        return items.stream().collect(Collectors.toMap(i -> TextNormalizer.normalize(i.getName()), Function.identity(),
                (a, b) -> a, java.util.LinkedHashMap::new));
    }
}
