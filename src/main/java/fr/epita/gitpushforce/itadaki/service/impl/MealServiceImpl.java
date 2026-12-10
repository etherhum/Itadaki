package fr.epita.gitpushforce.itadaki.service.impl;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import org.hibernate.Hibernate;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import fr.epita.gitpushforce.itadaki.ai.output.CorrectionIntent;
import fr.epita.gitpushforce.itadaki.ai.output.PlateRecognition;
import fr.epita.gitpushforce.itadaki.component.ImageProcessor;
import fr.epita.gitpushforce.itadaki.dto.AiStats;
import fr.epita.gitpushforce.itadaki.dto.Dtos.ConversationMessage;
import fr.epita.gitpushforce.itadaki.dto.Dtos.ManualEditRequest;
import fr.epita.gitpushforce.itadaki.dto.Dtos.ManualItem;
import fr.epita.gitpushforce.itadaki.dto.Dtos.MealDetail;
import fr.epita.gitpushforce.itadaki.dto.Dtos.MealSummary;
import fr.epita.gitpushforce.itadaki.dto.Dtos.MealUpdateRequest;
import fr.epita.gitpushforce.itadaki.dto.Dtos.PageResult;
import fr.epita.gitpushforce.itadaki.exception.NotFoodException;
import fr.epita.gitpushforce.itadaki.exception.NotFoundException;
import fr.epita.gitpushforce.itadaki.mapper.AnalysisAssembler;
import fr.epita.gitpushforce.itadaki.mapper.AnalysisMapper;
import fr.epita.gitpushforce.itadaki.model.Analysis;
import fr.epita.gitpushforce.itadaki.model.AnalysisItem;
import fr.epita.gitpushforce.itadaki.model.FoodReference;
import fr.epita.gitpushforce.itadaki.model.Meal;
import fr.epita.gitpushforce.itadaki.model.enums.AnalysisTrigger;
import fr.epita.gitpushforce.itadaki.model.enums.ItemSource;
import fr.epita.gitpushforce.itadaki.model.enums.MealType;
import fr.epita.gitpushforce.itadaki.repository.MealRepository;
import fr.epita.gitpushforce.itadaki.service.CorrectionInterpreter;
import fr.epita.gitpushforce.itadaki.service.FoodSearchService;
import fr.epita.gitpushforce.itadaki.service.MealService;
import fr.epita.gitpushforce.itadaki.service.NutritionGrounder;
import fr.epita.gitpushforce.itadaki.service.PhotoStorageService;
import fr.epita.gitpushforce.itadaki.service.PlateVisionService;
import fr.epita.gitpushforce.itadaki.service.ProfileService;
import fr.epita.gitpushforce.itadaki.util.CorrectionGuard;
import fr.epita.gitpushforce.itadaki.util.TextNormalizer;

import lombok.RequiredArgsConstructor;
import tools.jackson.databind.json.JsonMapper;

/**
 * Cœur métier : analyse d'une photo, corrections et historique des tentatives.
 *
 * <p>Les appels IA prennent plusieurs secondes : on ne les fait jamais dans une transaction.
 * {@link TransactionTemplate} ouvre des transactions courtes, juste pour lire ou enregistrer.
 */
@RequiredArgsConstructor
@Service
public class MealServiceImpl implements MealService {

    private final MealRepository meals;
    private final PhotoStorageService photos;
    private final ImageProcessor images;
    private final PlateVisionService vision;
    private final CorrectionInterpreter interpreter;
    private final NutritionGrounder grounder;
    private final AnalysisAssembler assembler;
    private final AnalysisMapper mapper;
    private final ProfileService profiles;
    private final FoodSearchService foods;
    private final TransactionTemplate tx;
    private final JsonMapper json;

    // =========================================================== 1. Analyse initiale

    @Override
    public MealDetail create(byte[] upload, MealType mealType, LocalDateTime eatenAt, String hint) {
        byte[] jpeg = images.normalize(upload); // JPEG de 1024 px max : l'inférence est beaucoup plus rapide
        LocalDateTime when = eatenAt == null ? LocalDateTime.now() : eatenAt;

        var meal = new Meal();
        meal.setPhotoKey(photos.store(jpeg)); // photo dans RustFS, seule la clé est en base
        meal.setEatenAt(when);
        meal.setMealType(mealType == null ? MealType.fromTime(when.toLocalTime()) : mealType);
        meal.setUserHint(hint == null || hint.isBlank() ? null : hint.strip());
        meal.setCreatedAt(Instant.now());
        meal.setAiSessionId("meal-" + UUID.randomUUID()); // une session de mémoire IA par photo
        long mealId = meals.save(meal).getId();

        try {
            vision.openSession(meal.getAiSessionId());
            // a) Le modèle vision décrit l'assiette : plat, ingrédients, grammes
            var seen = vision.recognize(meal.getAiSessionId(), jpeg, hint);
            PlateRecognition rec = seen.recognition();
            if (rec.ingredients().isEmpty()) {
                throw new NotFoodException(rec.description());
            }
            // b) Chaque ingrédient est relié à un aliment du référentiel (tool calling)
            var grounded = grounder.ground(rec.dishName(), names(rec), Map.of());
            // c) Java calcule les calories et les macros
            Analysis analysis = assembler.assemble(rec, grounded.byIngredient(), seen.stats().plus(grounded.stats()),
                    profiles.targets());
            analysis.setTrigger(AnalysisTrigger.INITIAL);
            return saveAttempt(mealId, analysis);
        } catch (RuntimeException e) {
            delete(mealId); // pas de repas sans analyse dans l'historique
            throw e;
        }
    }

    // =========================================================== 2. « Ce n'est pas ça, c'est … »

    @Override
    public MealDetail correct(long mealId, String feedback) {
        String text = feedback.strip();

        // Lecture de l'état actuel (le repas et la tentative retenue sont ensuite utilisés hors transaction)
        Meal meal = tx.execute(s -> {
            Meal m = load(mealId);
            Hibernate.initialize(currentOrLast(m).getItems());
            return m;
        });
        Analysis current = currentOrLast(meal);
        String currentText = describe(current);

        // a) Comprendre la phrase : « riz → quinoa », ajout, retrait, portion… (affiché « Compris : … »)
        var interpreted = interpreter.interpret(currentText, text);
        CorrectionIntent intent = interpreted.intent();

        // b) Toutes les corrections du repas, anciennes + nouvelle, deviennent des contraintes à respecter
        List<CorrectionIntent> allIntents = new ArrayList<>();
        for (Analysis a : meal.getAnalyses()) {
            if (a.getCorrectionIntentJson() != null) {
                allIntents.add(json.readValue(a.getCorrectionIntentJson(), CorrectionIntent.class));
            }
        }
        allIntents.add(intent);
        String constraints = constraintsText(allIntents, text);

        // c) Ré-analyse de la même photo, dans la session du repas (le modèle voit les tentatives précédentes)
        vision.openSession(meal.getAiSessionId());
        var seen = vision.recognizeWithCorrection(meal.getAiSessionId(), photos.load(meal.getPhotoKey()), Map.of(
                "feedback", text,
                "understood", blankTo(intent.understood(), text),
                "constraints", constraints,
                "attempt", current.getAttemptNumber(),
                "previous", currentText));
        PlateRecognition rec = seen.recognition();
        AiStats stats = interpreted.stats().plus(seen.stats());

        // d) Garde-fou en Java : les corrections ont-elles vraiment été appliquées ? Sinon, une relance.
        List<String> problems = CorrectionGuard.violations(rec, allIntents);
        if (!problems.isEmpty()) {
            var retried = vision.retry(meal.getAiSessionId(), "- " + String.join("\n- ", problems), constraints);
            stats = stats.plus(retried.stats());
            if (CorrectionGuard.violations(retried.recognition(), allIntents).size() <= problems.size()) {
                rec = retried.recognition();
            }
        }

        // e) Ancrage nutritionnel : les ingrédients inchangés gardent leur référence, seuls les nouveaux sont cherchés
        Map<String, String> knownCodes = new HashMap<>();
        for (AnalysisItem item : current.getItems()) {
            if (item.getFoodCode() != null) {
                knownCodes.put(TextNormalizer.normalize(item.getName()), item.getFoodCode());
            }
        }
        var grounded = grounder.ground(blankTo(rec.dishName(), current.getDishName()), names(rec), knownCodes);
        stats = stats.plus(grounded.stats());

        // f) Nouvelle tentative n+1 (les précédentes sont conservées)
        Analysis analysis = assembler.assemble(rec, grounded.byIngredient(), stats, profiles.targets());
        analysis.setTrigger(AnalysisTrigger.CORRECTION);
        analysis.setUserFeedback(text);
        analysis.setCorrectionUnderstood(intent.understood());
        analysis.setCorrectionIntentJson(json.writeValueAsString(intent));
        if (!CorrectionGuard.violations(rec, allIntents).isEmpty()) {
            analysis.getWarnings().add("L'IA n'a pas appliqué toutes vos corrections : vous pouvez les ajuster à la main");
        }
        return saveAttempt(mealId, analysis);
    }

    // =========================================================== 3. Ajout / retrait d'aliments à la main

    @Override
    public MealDetail manualEdit(long mealId, ManualEditRequest request) {
        MealDetail detail = tx.execute(s -> {
            Meal meal = load(mealId);
            Analysis base = currentOrLast(meal);

            var analysis = new Analysis();
            analysis.setTrigger(AnalysisTrigger.MANUAL_EDIT);
            analysis.setDishName(blankTo(request.dishName(), base.getDishName()));
            analysis.setDescription(base.getDescription());
            analysis.setCuisine(base.getCuisine());
            analysis.setConfidence(1.0);
            analysis.setCreatedAt(Instant.now());
            analysis.setChangeSummary("Valeurs ajustées à la main.");
            for (ManualItem m : request.items()) {
                analysis.addItem(manualItem(m, base));
            }
            assembler.recomputeTotals(analysis, profiles.targets());
            return save(meal, analysis);
        });
        // La mémoire IA du repas apprend la correction : les prochaines ré-analyses en tiendront compte.
        String sessionId = tx.execute(s -> load(mealId).getAiSessionId());
        vision.note(sessionId, "J'ai corrigé l'analyse à la main. Valeurs correctes : plat « " + request.dishName()
                + " », ingrédients : " + request.items().stream()
                        .map(i -> i.name() + " " + Math.round(i.grams()) + " g").collect(Collectors.joining(", ")) + ".");
        return detail;
    }

    /**
     * Valeurs d'un ingrédient saisi à la main, dans cet ordre :
     * aliment choisi dans la recherche, sinon même ingrédient dans la tentative de base (mis à l'échelle),
     * sinon meilleur résultat de la recherche locale.
     */
    private AnalysisItem manualItem(ManualItem m, Analysis base) {
        var item = new AnalysisItem();
        item.setName(m.name().strip());
        item.setGrams(m.grams());
        item.setConfidence(1.0);

        FoodReference ref = m.foodCode() == null ? null : foods.findByCode(m.foodCode()).orElse(null);
        AnalysisItem previous = base.getItems().stream()
                .filter(i -> TextNormalizer.normalize(i.getName()).equals(TextNormalizer.normalize(m.name())))
                .findFirst().orElse(null);

        if (ref == null && previous != null && previous.getGrams() > 0) {
            item.setNutrients(previous.getNutrients().scale(m.grams() / previous.getGrams()));
            item.setSource(previous.getSource());
            item.setFoodCode(previous.getFoodCode());
            item.setFoodName(previous.getFoodName());
            return item;
        }
        if (ref == null) {
            ref = foods.search(m.name(), 1).stream().findFirst().orElseThrow(() -> new IllegalArgumentException(
                    "Valeurs inconnues pour « " + m.name() + " » : choisissez un aliment dans la recherche"));
        }
        item.setNutrients(ref.forGrams(m.grams()));
        item.setSource(ItemSource.valueOf(ref.getSource().name()));
        item.setFoodCode(ref.getCode());
        item.setFoodName(ref.getName());
        return item;
    }

    // =========================================================== Consultation et gestion

    @Override
    public MealDetail get(long mealId) {
        return tx.execute(s -> mapper.detail(load(mealId), profiles.targets()));
    }

    @Override
    public PageResult<MealSummary> list(LocalDate from, LocalDate to, int page, int size) {
        LocalDateTime start = (from == null ? LocalDate.of(2000, 1, 1) : from).atStartOfDay();
        LocalDateTime end = (to == null ? LocalDate.now().plusYears(1) : to).plusDays(1).atStartOfDay();
        return tx.execute(s -> {
            var result = meals.findByEatenAtBetweenOrderByEatenAtDesc(start, end, PageRequest.of(page, size));
            return new PageResult<>(result.getContent().stream().map(mapper::summary).toList(), result.getNumber(),
                    result.getSize(), result.getTotalElements(), result.getTotalPages());
        });
    }

    /** Retenir une autre tentative : c'est elle qui compte dans les statistiques. */
    @Override
    public MealDetail select(long mealId, long analysisId) {
        return tx.execute(s -> {
            Meal meal = load(mealId);
            meal.setCurrentAnalysis(find(meal, analysisId));
            return mapper.detail(meal, profiles.targets());
        });
    }

    @Override
    public MealDetail update(long mealId, MealUpdateRequest request) {
        return tx.execute(s -> {
            Meal meal = load(mealId);
            if (request.mealType() != null) {
                meal.setMealType(request.mealType());
            }
            if (request.eatenAt() != null) {
                meal.setEatenAt(request.eatenAt());
            }
            return mapper.detail(meal, profiles.targets());
        });
    }

    /** Supprime le repas (et ses tentatives en cascade), sa photo et sa mémoire IA. */
    @Override
    public void delete(long mealId) {
        Meal meal = tx.execute(s -> {
            Meal m = load(mealId);
            m.setCurrentAnalysis(null); // casse la référence circulaire Meal ↔ Analysis avant la suppression
            meals.flush();
            meals.delete(m);
            return m;
        });
        vision.deleteSession(meal.getAiSessionId());
        photos.delete(meal.getPhotoKey());
    }

    @Override
    public byte[] photo(long mealId) {
        return photos.load(tx.execute(s -> load(mealId).getPhotoKey()));
    }

    /** Fil de la conversation avec le modèle, tel que conservé par la mémoire de session Spring AI. */
    @Override
    public List<ConversationMessage> conversation(long mealId) {
        String sessionId = tx.execute(s -> load(mealId).getAiSessionId());
        return vision.conversation(sessionId).stream()
                .map(m -> new ConversationMessage(m.getMessageType().getValue(), m.getText(),
                        m instanceof UserMessage u && !u.getMedia().isEmpty()))
                .toList();
    }

    // =========================================================== Utilitaires

    private MealDetail saveAttempt(long mealId, Analysis analysis) {
        return tx.execute(s -> save(load(mealId), analysis));
    }

    /** Ajoute la tentative au repas et la retient comme tentative courante. */
    private MealDetail save(Meal meal, Analysis analysis) {
        meal.addAnalysis(analysis);
        meals.flush(); // l'analyse doit avoir un id avant d'être référencée par le repas
        meal.setCurrentAnalysis(analysis);
        return mapper.detail(meal, profiles.targets());
    }

    private Meal load(long mealId) {
        return meals.findWithAnalyses(mealId).orElseThrow(() -> new NotFoundException("Repas", mealId));
    }

    private static Analysis currentOrLast(Meal meal) {
        if (meal.getCurrentAnalysis() != null) {
            return meal.getCurrentAnalysis();
        }
        if (meal.getAnalyses().isEmpty()) {
            throw new IllegalArgumentException("Ce repas n'a pas encore d'analyse");
        }
        return meal.getAnalyses().getLast();
    }

    private static Analysis find(Meal meal, long analysisId) {
        return meal.getAnalyses().stream().filter(a -> a.getId() == analysisId).findFirst()
                .orElseThrow(() -> new NotFoundException("Analyse", analysisId));
    }

    private static List<String> names(PlateRecognition rec) {
        return rec.ingredients().stream().map(PlateRecognition.RecognizedIngredient::name)
                .filter(n -> n != null && !n.isBlank()).toList();
    }

    /** Résumé texte d'une tentative, injecté dans les prompts de correction. */
    static String describe(Analysis a) {
        var sb = new StringBuilder("Plat : ").append(a.getDishName()).append("\nIngrédients :\n");
        for (AnalysisItem i : a.getItems()) {
            sb.append("- ").append(i.getName()).append(" : ").append(Math.round(i.getGrams())).append(" g (")
                    .append(Math.round(i.getNutrients().kcal())).append(" kcal)\n");
        }
        var t = a.getTotals();
        return sb.append("Total : ").append(Math.round(t.kcal())).append(" kcal, ").append(t.proteins())
                .append(" g protéines, ").append(t.carbs()).append(" g glucides, ").append(t.fat()).append(" g lipides")
                .toString();
    }

    /** Liste numérotée des contraintes (« 1. Ce n'est pas « riz » mais « quinoa » »…). */
    private static String constraintsText(List<CorrectionIntent> intents, String latestFeedback) {
        List<String> lines = intents.stream().flatMap(i -> i.asConstraints().stream()).distinct().toList();
        if (lines.isEmpty()) {
            lines = List.of(latestFeedback);
        }
        var sb = new StringBuilder();
        for (int i = 0; i < lines.size(); i++) {
            sb.append(i + 1).append(". ").append(lines.get(i)).append('\n');
        }
        return sb.toString().strip();
    }

    private static String blankTo(String s, String fallback) {
        return s == null || s.isBlank() ? fallback : s.strip();
    }
}
