package fr.epita.gitpushforce.itadaki.service.impl;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import fr.epita.gitpushforce.itadaki.ai.output.CorrectionIntent;
import fr.epita.gitpushforce.itadaki.ai.output.CorrectionIntent.Replacement;
import fr.epita.gitpushforce.itadaki.ai.output.PlateRecognition;
import fr.epita.gitpushforce.itadaki.ai.output.PlateRecognition.RecognizedIngredient;
import fr.epita.gitpushforce.itadaki.component.ImageProcessor;
import fr.epita.gitpushforce.itadaki.component.MealScoreCalculator;
import fr.epita.gitpushforce.itadaki.dto.AiStats;
import fr.epita.gitpushforce.itadaki.dto.Dtos.ManualEditRequest;
import fr.epita.gitpushforce.itadaki.dto.Dtos.ManualItem;
import fr.epita.gitpushforce.itadaki.dto.Dtos.MealDetail;
import fr.epita.gitpushforce.itadaki.dto.Dtos.MealUpdateRequest;
import fr.epita.gitpushforce.itadaki.dto.NutritionTargets;
import fr.epita.gitpushforce.itadaki.exception.AiUnavailableException;
import fr.epita.gitpushforce.itadaki.exception.NotFoodException;
import fr.epita.gitpushforce.itadaki.exception.NotFoundException;
import fr.epita.gitpushforce.itadaki.mapper.AnalysisAssembler;
import fr.epita.gitpushforce.itadaki.mapper.AnalysisMapper;
import fr.epita.gitpushforce.itadaki.model.Analysis;
import fr.epita.gitpushforce.itadaki.model.AnalysisItem;
import fr.epita.gitpushforce.itadaki.model.FoodReference;
import fr.epita.gitpushforce.itadaki.model.Meal;
import fr.epita.gitpushforce.itadaki.model.Nutrients;
import fr.epita.gitpushforce.itadaki.model.enums.AnalysisTrigger;
import fr.epita.gitpushforce.itadaki.model.enums.FoodSource;
import fr.epita.gitpushforce.itadaki.model.enums.ItemSource;
import fr.epita.gitpushforce.itadaki.model.enums.MealType;
import fr.epita.gitpushforce.itadaki.repository.MealRepository;
import fr.epita.gitpushforce.itadaki.service.CorrectionInterpreter;
import fr.epita.gitpushforce.itadaki.service.FoodSearchService;
import fr.epita.gitpushforce.itadaki.service.NutritionGrounder;
import fr.epita.gitpushforce.itadaki.service.PhotoStorageService;
import fr.epita.gitpushforce.itadaki.service.PlateVisionService;
import fr.epita.gitpushforce.itadaki.service.ProfileService;

import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Orchestration du cœur métier, avec l'IA, le stockage et la base remplacés par des doublures. */
class MealServiceImplTest {

    private static final byte[] UPLOAD = { 1, 2, 3 };
    private static final byte[] JPEG = { 9, 9 };
    private static final NutritionTargets TARGETS = new NutritionTargets(1500, 2000, 2000, 125, 225, 67, 28, false);

    private final MealRepository meals = mock(MealRepository.class);
    private final PhotoStorageService photos = mock(PhotoStorageService.class);
    private final ImageProcessor images = mock(ImageProcessor.class);
    private final PlateVisionService vision = mock(PlateVisionService.class);
    private final CorrectionInterpreter interpreter = mock(CorrectionInterpreter.class);
    private final NutritionGrounder grounder = mock(NutritionGrounder.class);
    private final AnalysisMapper mapper = mock(AnalysisMapper.class);
    private final ProfileService profiles = mock(ProfileService.class);
    private final FoodSearchService foods = mock(FoodSearchService.class);
    private final TransactionTemplate tx = mock(TransactionTemplate.class);
    private final JsonMapper json = JsonMapper.builder().build();

    private MealServiceImpl service;
    private Meal saved; // dernier repas enregistré par meals.save()

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        service = new MealServiceImpl(meals, photos, images, vision, interpreter, grounder,
                new AnalysisAssembler(new MealScoreCalculator()), mapper, profiles, foods, tx, json);
        // Le TransactionTemplate exécute simplement le callback
        when(tx.execute(any())).thenAnswer(inv -> ((TransactionCallback<Object>) inv.getArgument(0)).doInTransaction(null));
        when(profiles.targets()).thenReturn(TARGETS);
        when(images.normalize(any())).thenReturn(JPEG);
        when(photos.store(any())).thenReturn("meals/2026/12/abc.jpg");
        when(photos.load(anyString())).thenReturn(JPEG);
        when(meals.save(any(Meal.class))).thenAnswer(inv -> {
            Meal m = inv.getArgument(0);
            m.setId(1L);
            saved = m;
            return m;
        });
        when(meals.findWithAnalyses(anyLong())).thenAnswer(inv -> Optional.ofNullable(saved));
        when(mapper.detail(any(), any())).thenAnswer(inv -> {
            Meal m = inv.getArgument(0);
            return new MealDetail(m.getId(), "/photo", m.getMealType(), m.getEatenAt(), m.getCreatedAt(), m.getUserHint(),
                    m.getCurrentAnalysis() == null ? null : m.getCurrentAnalysis().getId(), List.of());
        });
    }

    // ------------------------------------------------------------------ helpers

    private static RecognizedIngredient ing(String name, double grams, double kcal, double p, double c, double f) {
        return new RecognizedIngredient(name, grams, kcal, p, c, f, 1, 0.9);
    }

    private static PlateRecognition plate(String dish, RecognizedIngredient... ingredients) {
        return new PlateRecognition(true, dish, "photo", "libanaise", 0.9, List.of(ingredients), List.of(), "");
    }

    private static PlateVisionService.Result seen(PlateRecognition rec) {
        return new PlateVisionService.Result(rec, new AiStats("gemma4", 100, 10, 5));
    }

    /** Repas existant (id 1) avec une première tentative « bowl de riz au poulet ». */
    private Meal storedMeal() {
        var meal = new Meal();
        meal.setId(1L);
        meal.setPhotoKey("meals/2026/12/abc.jpg");
        meal.setAiSessionId("meal-xyz");
        meal.setMealType(MealType.LUNCH);
        meal.setEatenAt(LocalDateTime.of(2026, 12, 9, 12, 0));
        var a = new Analysis();
        a.setId(10L);
        a.setTrigger(AnalysisTrigger.INITIAL);
        a.setDishName("Bowl de riz au poulet");
        a.setTotals(new Nutrients(400, 30, 40, 10, 3));
        a.addItem(item("riz blanc cuit", 150, "gen-riz", new Nutrients(195, 4, 42, 0.5, 0.8)));
        a.addItem(item("poulet rôti", 120, "gen-poulet", new Nutrients(205, 30, 0, 9, 0)));
        meal.addAnalysis(a);
        meal.setCurrentAnalysis(a);
        when(meals.findWithAnalyses(1L)).thenReturn(Optional.of(meal));
        return meal;
    }

    private static AnalysisItem item(String name, double grams, String code, Nutrients n) {
        var i = new AnalysisItem();
        i.setName(name);
        i.setGrams(grams);
        i.setFoodCode(code);
        i.setFoodName(name);
        i.setSource(ItemSource.GENERIC);
        i.setNutrients(n);
        return i;
    }

    private static FoodReference ref(String code, String name, double kcal) {
        var f = new FoodReference();
        f.setCode(code);
        f.setName(name);
        f.setSource(FoodSource.GENERIC);
        f.setKcal100g(kcal);
        f.setProteins100g(10);
        f.setCarbs100g(20);
        f.setFat100g(5);
        return f;
    }

    private void groundsNothing() {
        when(grounder.ground(any(), any(), any())).thenReturn(new NutritionGrounder.Result(Map.of(), AiStats.NONE));
    }

    private static CorrectionInterpreter.Result intent(CorrectionIntent intent) {
        return new CorrectionInterpreter.Result(intent, new AiStats("gemma4", 50, 5, 2));
    }

    private static CorrectionIntent riceToQuinoa() {
        return new CorrectionIntent("Le riz est du quinoa", "", List.of(new Replacement("riz blanc cuit", "quinoa")),
                List.of(), List.of(), List.of(), "");
    }

    // ------------------------------------------------------------------ 1. analyse initiale

    @Test
    void createRunsTheWholePipelineAndStoresAttemptOne() {
        when(vision.recognize(anyString(), eq(JPEG), eq("  c'est libanais ")))
                .thenReturn(seen(plate("Houmous", ing("houmous", 100, 170, 8, 14, 10))));
        groundsNothing();

        var detail = service.create(UPLOAD, null, LocalDateTime.of(2026, 12, 9, 8, 30), "  c'est libanais ");

        var captor = ArgumentCaptor.forClass(Meal.class);
        verify(meals).save(captor.capture());
        Meal meal = captor.getValue();
        assertThat(meal.getPhotoKey()).isEqualTo("meals/2026/12/abc.jpg");
        assertThat(meal.getMealType()).isEqualTo(MealType.BREAKFAST); // déduit de 8 h 30
        assertThat(meal.getUserHint()).isEqualTo("c'est libanais");
        assertThat(meal.getAiSessionId()).startsWith("meal-");
        assertThat(meal.getAnalyses()).hasSize(1);
        var analysis = meal.getCurrentAnalysis();
        assertThat(analysis.getTrigger()).isEqualTo(AnalysisTrigger.INITIAL);
        assertThat(analysis.getAttemptNumber()).isEqualTo(1);
        assertThat(analysis.getDishName()).isEqualTo("Houmous");
        assertThat(detail.id()).isEqualTo(1L);
        verify(vision).openSession(meal.getAiSessionId());
        verify(photos).store(JPEG);
    }

    @Test
    void createKeepsAnExplicitMealTypeAndDropsABlankHint() {
        when(vision.recognize(anyString(), any(), any())).thenReturn(seen(plate("Pain", ing("pain", 50, 250, 8, 50, 2))));
        groundsNothing();

        service.create(UPLOAD, MealType.SNACK, null, "   ");

        var captor = ArgumentCaptor.forClass(Meal.class);
        verify(meals).save(captor.capture());
        assertThat(captor.getValue().getMealType()).isEqualTo(MealType.SNACK);
        assertThat(captor.getValue().getUserHint()).isNull();
        assertThat(captor.getValue().getEatenAt()).isNotNull();
    }

    @Test
    void createWithoutFoodRollsBackTheMealPhotoAndAiSession() {
        var meal = storedMeal();
        when(vision.recognize(anyString(), any(), any())).thenReturn(seen(
                new PlateRecognition(false, "", "un paysage", "", 0.9, List.of(), List.of(), "")));

        assertThatThrownBy(() -> service.create(UPLOAD, MealType.LUNCH, null, null))
                .isInstanceOf(NotFoodException.class).hasMessageContaining("un paysage");

        verify(meals).delete(any(Meal.class));
        verify(vision).deleteSession(anyString());
        verify(photos).delete(meal.getPhotoKey());
    }

    @Test
    void createCleansUpWhenTheModelIsUnavailable() {
        storedMeal();
        when(vision.recognize(anyString(), any(), any())).thenThrow(new AiUnavailableException("Ollama arrêté", null));

        assertThatThrownBy(() -> service.create(UPLOAD, null, null, null)).isInstanceOf(AiUnavailableException.class);

        verify(meals).delete(any(Meal.class));
        verify(photos).delete(anyString());
    }

    @Test
    void createRejectsAnUnreadableImageBeforeStoringAnything() {
        when(images.normalize(any())).thenThrow(new IllegalArgumentException("Image illisible"));

        assertThatThrownBy(() -> service.create(UPLOAD, null, null, null)).isInstanceOf(IllegalArgumentException.class);

        verify(photos, never()).store(any());
        verify(meals, never()).save(any());
    }

    // ------------------------------------------------------------------ 2. corrections

    @Test
    void correctionRunsAFreshAnalysisInTheSameSessionAndStoresAttemptTwo() {
        var meal = storedMeal();
        when(interpreter.interpret(anyString(), eq("c'est du quinoa"))).thenReturn(intent(riceToQuinoa()));
        when(vision.recognizeWithCorrection(eq("meal-xyz"), eq(JPEG), anyMap())).thenReturn(seen(
                plate("Bowl de quinoa au poulet", ing("quinoa cuit", 150, 120, 4, 21, 1.9), ing("poulet rôti", 120, 170, 25, 0, 7))));
        groundsNothing();

        service.correct(1L, "  c'est du quinoa ");

        assertThat(meal.getAnalyses()).hasSize(2);
        var attempt = meal.getCurrentAnalysis();
        assertThat(attempt.getAttemptNumber()).isEqualTo(2);
        assertThat(attempt.getTrigger()).isEqualTo(AnalysisTrigger.CORRECTION);
        assertThat(attempt.getUserFeedback()).isEqualTo("c'est du quinoa");
        assertThat(attempt.getCorrectionUnderstood()).isEqualTo("Le riz est du quinoa");
        assertThat(attempt.getCorrectionIntentJson()).contains("quinoa");
        assertThat(attempt.getWarnings()).noneMatch(w -> w.contains("corrections"));
        // la mémoire de la session est réutilisée, pas une nouvelle conversation
        verify(vision).openSession("meal-xyz");
        verify(vision, never()).retry(any(), any(), any());
    }

    @Test
    @SuppressWarnings("unchecked")
    void correctionSendsEveryConstraintAndThePreviousAnalysisToTheModel() throws Exception {
        var meal = storedMeal();
        // une correction antérieure (« pas de poulet ») est rejouée avec la nouvelle
        meal.getCurrentAnalysis().setCorrectionIntentJson(json.writeValueAsString(
                new CorrectionIntent("Sans poulet", "", List.of(), List.of(), List.of("poulet"), List.of(), "")));
        when(interpreter.interpret(anyString(), anyString())).thenReturn(intent(riceToQuinoa()));
        when(vision.recognizeWithCorrection(any(), any(), anyMap())).thenReturn(seen(
                plate("Bowl de quinoa", ing("quinoa cuit", 150, 120, 4, 21, 1.9))));
        groundsNothing();

        service.correct(1L, "c'est du quinoa");

        var params = ArgumentCaptor.forClass(Map.class);
        verify(vision).recognizeWithCorrection(eq("meal-xyz"), any(), params.capture());
        Map<String, Object> p = params.getValue();
        assertThat((String) p.get("constraints")).contains("1. ").contains("PAS : poulet").contains("quinoa");
        assertThat((String) p.get("previous")).contains("Bowl de riz au poulet").contains("riz blanc cuit : 150 g");
        assertThat(p).containsEntry("feedback", "c'est du quinoa").containsEntry("attempt", 1);
    }

    @Test
    void correctionReusesTheReferencesOfIngredientsThatDidNotChange() {
        storedMeal();
        when(interpreter.interpret(anyString(), anyString())).thenReturn(intent(riceToQuinoa()));
        when(vision.recognizeWithCorrection(any(), any(), anyMap())).thenReturn(seen(
                plate("Bowl", ing("quinoa cuit", 150, 120, 4, 21, 1.9), ing("poulet rôti", 120, 170, 25, 0, 7))));
        groundsNothing();

        service.correct(1L, "c'est du quinoa");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, String>> known = ArgumentCaptor.forClass(Map.class);
        verify(grounder).ground(eq("Bowl"), eq(List.of("quinoa cuit", "poulet rôti")), known.capture());
        assertThat(known.getValue()).containsEntry("poulet roti", "gen-poulet").containsEntry("riz blanc cuit", "gen-riz");
    }

    @Test
    void guardTriggersOneRetryAndTheBetterAnswerIsKept() {
        var meal = storedMeal();
        when(interpreter.interpret(anyString(), anyString())).thenReturn(intent(riceToQuinoa()));
        // 1re réponse : le modèle ignore la correction
        when(vision.recognizeWithCorrection(any(), any(), anyMap())).thenReturn(seen(
                plate("Bowl de riz", ing("riz blanc cuit", 150, 130, 2.7, 28, 0.3))));
        // la relance l'applique
        when(vision.retry(eq("meal-xyz"), anyString(), anyString())).thenReturn(seen(
                plate("Bowl de quinoa", ing("quinoa cuit", 150, 120, 4, 21, 1.9))));
        groundsNothing();

        service.correct(1L, "c'est du quinoa");

        var problems = ArgumentCaptor.forClass(String.class);
        verify(vision).retry(eq("meal-xyz"), problems.capture(), anyString());
        assertThat(problems.getValue()).startsWith("- ").contains("quinoa");
        var attempt = meal.getCurrentAnalysis();
        assertThat(attempt.getDishName()).isEqualTo("Bowl de quinoa");
        assertThat(attempt.getWarnings()).noneMatch(w -> w.contains("corrections"));
    }

    @Test
    void whenTheRetryAlsoFailsTheUserIsWarned() {
        var meal = storedMeal();
        when(interpreter.interpret(anyString(), anyString())).thenReturn(intent(riceToQuinoa()));
        var stubborn = seen(plate("Bowl de riz", ing("riz blanc cuit", 150, 130, 2.7, 28, 0.3)));
        when(vision.recognizeWithCorrection(any(), any(), anyMap())).thenReturn(stubborn);
        when(vision.retry(any(), anyString(), anyString())).thenReturn(stubborn);
        groundsNothing();

        service.correct(1L, "c'est du quinoa");

        assertThat(meal.getCurrentAnalysis().getWarnings()).anyMatch(w -> w.contains("n'a pas appliqué toutes vos corrections"));
    }

    @Test
    void correctionOfAMealWithoutAnyAttemptIsRejected() {
        var meal = new Meal();
        meal.setId(1L);
        when(meals.findWithAnalyses(1L)).thenReturn(Optional.of(meal));

        assertThatThrownBy(() -> service.correct(1L, "x")).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("pas encore d'analyse");
    }

    @Test
    void correctionOfAnUnknownMealIs404() {
        when(meals.findWithAnalyses(99L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.correct(99L, "x")).isInstanceOf(NotFoundException.class);
    }

    @Test
    void describeSummarisesAnAttemptForThePrompts() {
        var a = storedMeal().getCurrentAnalysis();
        assertThat(MealServiceImpl.describe(a)).startsWith("Plat : Bowl de riz au poulet")
                .contains("- riz blanc cuit : 150 g (195 kcal)").contains("Total : 400 kcal, 30.0 g protéines");
    }

    // ------------------------------------------------------------------ 3. édition manuelle

    @Test
    void manualEditScalesAnExistingIngredientAndUsesTheChosenFood() {
        var meal = storedMeal();
        when(foods.findByCode("gen-quinoa")).thenReturn(Optional.of(ref("gen-quinoa", "Quinoa cuit", 120)));

        service.manualEdit(1L, new ManualEditRequest("Bowl maison", List.of(
                new ManualItem("riz blanc cuit", 300, null),   // même ingrédient : valeurs ×2
                new ManualItem("quinoa", 100, "gen-quinoa")))); // choisi dans la recherche

        var attempt = meal.getCurrentAnalysis();
        assertThat(attempt.getTrigger()).isEqualTo(AnalysisTrigger.MANUAL_EDIT);
        assertThat(attempt.getAttemptNumber()).isEqualTo(2);
        assertThat(attempt.getDishName()).isEqualTo("Bowl maison");
        assertThat(attempt.getItems()).hasSize(2);
        assertThat(attempt.getItems().get(0).getNutrients().kcal()).isEqualTo(390);
        assertThat(attempt.getItems().get(1).getFoodCode()).isEqualTo("gen-quinoa");
        assertThat(attempt.getItems().get(1).getNutrients().kcal()).isEqualTo(120);
        assertThat(attempt.getTotals().kcal()).isEqualTo(510);
        assertThat(attempt.getConfidence()).isEqualTo(1.0);
    }

    @Test
    void manualEditTeachesTheAiMemory() {
        storedMeal();
        service.manualEdit(1L, new ManualEditRequest("Bowl", List.of(new ManualItem("riz blanc cuit", 200, null))));

        var note = ArgumentCaptor.forClass(String.class);
        verify(vision).note(eq("meal-xyz"), note.capture());
        assertThat(note.getValue()).contains("J'ai corrigé l'analyse à la main").contains("Bowl").contains("riz blanc cuit 200 g");
    }

    @Test
    void manualEditFallsBackOnTheLocalSearchForANewIngredient() {
        var meal = storedMeal();
        when(foods.search("skyr", 1)).thenReturn(List.of(ref("gen-skyr", "Skyr", 60)));

        service.manualEdit(1L, new ManualEditRequest(" ", List.of(new ManualItem("skyr", 200, null))));

        var attempt = meal.getCurrentAnalysis();
        assertThat(attempt.getDishName()).isEqualTo("Bowl de riz au poulet"); // nom conservé si vide
        assertThat(attempt.getItems().getFirst().getFoodName()).isEqualTo("Skyr");
        assertThat(attempt.getItems().getFirst().getNutrients().kcal()).isEqualTo(120);
    }

    @Test
    void manualEditWithAnUnknownIngredientAsksForASearch() {
        storedMeal();
        when(foods.search(anyString(), anyInt())).thenReturn(List.of());

        assertThatThrownBy(() -> service.manualEdit(1L, new ManualEditRequest("Plat",
                List.of(new ManualItem("truc inconnu", 100, null)))))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("choisissez un aliment");
        verify(vision, never()).note(any(), any());
    }

    // ------------------------------------------------------------------ consultation et gestion

    @Test
    void getReturnsTheMealDetail() {
        storedMeal();
        assertThat(service.get(1L).id()).isEqualTo(1L);
    }

    @Test
    void getUnknownMealIs404() {
        when(meals.findWithAnalyses(5L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.get(5L)).isInstanceOf(NotFoundException.class).hasMessageContaining("5");
    }

    @Test
    void listBuildsADateRangeAndMapsThePage() {
        var meal = storedMeal();
        when(meals.findByEatenAtBetweenOrderByEatenAtDesc(any(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(meal), PageRequest.of(1, 5), 11));

        var page = service.list(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 9), 1, 5);

        assertThat(page.page()).isEqualTo(1);
        assertThat(page.size()).isEqualTo(5);
        assertThat(page.totalElements()).isEqualTo(11);
        assertThat(page.totalPages()).isEqualTo(3);
        assertThat(page.content()).hasSize(1);
        verify(meals).findByEatenAtBetweenOrderByEatenAtDesc(LocalDate.of(2026, 12, 1).atStartOfDay(),
                LocalDate.of(2026, 12, 10).atStartOfDay(), PageRequest.of(1, 5));
    }

    @Test
    void listWithoutBoundsCoversEverything() {
        when(meals.findByEatenAtBetweenOrderByEatenAtDesc(any(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        service.list(null, null, 0, 20);

        var from = ArgumentCaptor.forClass(LocalDateTime.class);
        var to = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(meals).findByEatenAtBetweenOrderByEatenAtDesc(from.capture(), to.capture(), any(Pageable.class));
        assertThat(from.getValue()).isEqualTo(LocalDate.of(2000, 1, 1).atStartOfDay());
        assertThat(to.getValue()).isAfter(LocalDateTime.now().plusMonths(11));
    }

    @Test
    void selectingAnEarlierAttemptMakesItTheCurrentOne() {
        var meal = storedMeal();
        var second = new Analysis();
        second.setId(11L);
        second.setDishName("Bowl de quinoa");
        meal.addAnalysis(second);
        meal.setCurrentAnalysis(second);

        service.select(1L, 10L);

        assertThat(meal.getCurrentAnalysis().getId()).isEqualTo(10L);
    }

    @Test
    void selectingAnUnknownAttemptIs404() {
        storedMeal();
        assertThatThrownBy(() -> service.select(1L, 999L)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void updateChangesOnlyTheProvidedFields() {
        var meal = storedMeal();

        service.update(1L, new MealUpdateRequest(null, LocalDateTime.of(2026, 12, 8, 19, 0)));
        assertThat(meal.getMealType()).isEqualTo(MealType.LUNCH);
        assertThat(meal.getEatenAt()).isEqualTo(LocalDateTime.of(2026, 12, 8, 19, 0));

        service.update(1L, new MealUpdateRequest(MealType.DINNER, null));
        assertThat(meal.getMealType()).isEqualTo(MealType.DINNER);
        assertThat(meal.getEatenAt()).isEqualTo(LocalDateTime.of(2026, 12, 8, 19, 0));
    }

    @Test
    void deleteRemovesTheMealThePhotoAndTheAiMemory() {
        var meal = storedMeal();

        service.delete(1L);

        assertThat(meal.getCurrentAnalysis()).isNull(); // référence circulaire cassée avant la suppression
        verify(meals).delete(meal);
        verify(vision).deleteSession("meal-xyz");
        verify(photos).delete("meals/2026/12/abc.jpg");
    }

    @Test
    void photoIsLoadedFromObjectStorage() {
        storedMeal();
        assertThat(service.photo(1L)).isEqualTo(JPEG);
        verify(photos).load("meals/2026/12/abc.jpg");
    }

    @Test
    void conversationExposesRolesAndWhetherAMessageCarriesTheImage() {
        storedMeal();
        var withImage = UserMessage.builder().text("Analyse cette assiette")
                .media(new org.springframework.ai.content.Media(org.springframework.util.MimeTypeUtils.IMAGE_JPEG,
                        new org.springframework.core.io.ByteArrayResource(JPEG)))
                .build();
        when(vision.conversation("meal-xyz")).thenReturn(List.of(withImage, new UserMessage("Ce n'est pas du riz"),
                new AssistantMessage("{\"dishName\":\"Bowl\"}")));

        var messages = service.conversation(1L);

        assertThat(messages).extracting(m -> m.role()).containsExactly("user", "user", "assistant");
        assertThat(messages).extracting(m -> m.withImage()).containsExactly(true, false, false);
        assertThat(messages.get(2).text()).contains("Bowl");
    }
}
