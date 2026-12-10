package fr.epita.gitpushforce.itadaki.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import fr.epita.gitpushforce.itadaki.dto.Dtos.ConversationMessage;
import fr.epita.gitpushforce.itadaki.dto.Dtos.ManualEditRequest;
import fr.epita.gitpushforce.itadaki.dto.Dtos.MealDetail;
import fr.epita.gitpushforce.itadaki.dto.Dtos.MealSummary;
import fr.epita.gitpushforce.itadaki.dto.Dtos.MealUpdateRequest;
import fr.epita.gitpushforce.itadaki.dto.Dtos.PageResult;
import fr.epita.gitpushforce.itadaki.model.enums.MealType;

/**
 * Cœur métier : analyse d'une photo, corrections et historique des tentatives.
 */
public interface MealService {

    MealDetail create(byte[] upload, MealType mealType, LocalDateTime eatenAt, String hint);

    MealDetail correct(long mealId, String feedback);

    MealDetail manualEdit(long mealId, ManualEditRequest request);

    MealDetail get(long mealId);

    PageResult<MealSummary> list(LocalDate from, LocalDate to, int page, int size);

    /** Retenir une autre tentative : c'est elle qui compte dans les statistiques. */
    MealDetail select(long mealId, long analysisId);

    MealDetail update(long mealId, MealUpdateRequest request);

    /** Supprime le repas (et ses tentatives en cascade), sa photo et sa mémoire IA. */
    void delete(long mealId);

    byte[] photo(long mealId);

    /** Fil de la conversation avec le modèle, tel que conservé par la mémoire de session Spring AI. */
    List<ConversationMessage> conversation(long mealId);
}
