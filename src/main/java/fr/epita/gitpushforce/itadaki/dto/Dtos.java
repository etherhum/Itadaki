package fr.epita.gitpushforce.itadaki.dto;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import fr.epita.gitpushforce.itadaki.model.Nutrients;
import fr.epita.gitpushforce.itadaki.model.enums.AnalysisTrigger;
import fr.epita.gitpushforce.itadaki.model.enums.ItemSource;
import fr.epita.gitpushforce.itadaki.model.enums.MealType;

/** DTO de l'API repas / analyses. */
public final class Dtos {

    private Dtos() {
    }

    public record MealSummary(
            long id,
            String photoUrl,
            MealType mealType,
            LocalDateTime eatenAt,
            String dishName,
            Nutrients totals,
            String healthGrade,
            int healthScore,
            int attempts,
            boolean corrected) {
    }

    public record MealDetail(
            long id,
            String photoUrl,
            MealType mealType,
            LocalDateTime eatenAt,
            Instant createdAt,
            String userHint,
            Long currentAnalysisId,
            List<AnalysisView> analyses) {
    }

    public record AnalysisView(
            long id,
            int attemptNumber,
            AnalysisTrigger trigger,
            boolean current,
            String userFeedback,
            String correctionUnderstood,
            String changeSummary,
            String dishName,
            String description,
            String cuisine,
            double confidence,
            List<String> alternatives,
            Nutrients totals,
            double totalGrams,
            MealScore score,
            List<String> warnings,
            String aiModel,
            Long durationMs,
            Integer promptTokens,
            Integer completionTokens,
            Instant createdAt,
            List<ItemView> items,
            AnalysisDiff diffFromPrevious) {
    }

    public record ItemView(
            long id,
            String name,
            double grams,
            Nutrients nutrients,
            ItemSource source,
            String foodCode,
            String foodName,
            double confidence,
            String note) {
    }

    /** Écart entre deux tentatives : ce que la correction a changé. */
    public record AnalysisDiff(
            int fromAttempt,
            int toAttempt,
            String fromDish,
            String toDish,
            boolean dishChanged,
            List<String> added,
            List<String> removed,
            List<ItemChange> changed,
            Nutrients delta) {
    }

    public record ItemChange(String name, double gramsBefore, double gramsAfter, double kcalBefore, double kcalAfter) {
    }

    public record CorrectionRequest(
            @NotBlank @Size(max = 1000) String feedback) {
    }

    public record ManualEditRequest(
            @Size(max = 255) String dishName,
            @NotEmpty @Valid List<ManualItem> items) {
    }

    /** Aliment gardé ou ajouté à la main ; {@code foodCode} = aliment choisi dans la recherche. */
    public record ManualItem(
            @NotBlank @Size(max = 255) String name,
            @Positive double grams,
            String foodCode) {
    }

    public record MealUpdateRequest(MealType mealType, LocalDateTime eatenAt) {
    }

    public record ConversationMessage(String role, String text, boolean withImage) {
    }

    public record PageResult<T>(List<T> content, int page, int size, long totalElements, int totalPages) {
    }
}
