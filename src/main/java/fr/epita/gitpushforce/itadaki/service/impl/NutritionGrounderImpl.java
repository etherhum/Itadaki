package fr.epita.gitpushforce.itadaki.service.impl;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import fr.epita.gitpushforce.itadaki.ai.Prompts;
import fr.epita.gitpushforce.itadaki.dto.AiStats;
import fr.epita.gitpushforce.itadaki.model.FoodReference;
import fr.epita.gitpushforce.itadaki.model.enums.FoodSource;
import fr.epita.gitpushforce.itadaki.service.FoodSearchService;
import fr.epita.gitpushforce.itadaki.service.NutritionGrounder;
import fr.epita.gitpushforce.itadaki.util.TextNormalizer;

import lombok.RequiredArgsConstructor;

/**
 * Étape « ancrage nutritionnel » (tool calling) : pour chaque ingrédient vu sur la photo, le modèle appelle
 * l'outil {@code searchFoods} puis choisit l'aliment de référence le plus adapté (Open Food Facts ou générique).
 * Les valeurs nutritionnelles viennent donc d'une base, pas de l'imagination du modèle.
 */
@Service
@RequiredArgsConstructor
public class NutritionGrounderImpl implements NutritionGrounder {

    private static final Logger log = LoggerFactory.getLogger(NutritionGrounderImpl.class);

    /** Ligne de réponse attendue : « - riz blanc cuit => gen-riz-blanc » (ou « => AUCUN »). */
    private static final Pattern LINE =
            Pattern.compile("^\\s*[-*•]?\\s*(.+?)\\s*(?:=>|->|:)\\s*`?([A-Za-z0-9-]+|AUCUN)`?\\s*$");

    /** Choix du modèle pour un ingrédient (code vide = aucun aliment ne convient). */

    @Qualifier("nutrition")
    private final ChatClient nutrition;
    private final FoodSearchService foods;

    /**
     * @param ingredients noms des ingrédients à ancrer
     * @param known       ingrédient normalisé → code déjà choisi à la tentative précédente (réutilisé sans IA)
     */
    @Override
    public Result ground(String dish, List<String> ingredients, Map<String, String> known) {
        Map<String, FoodReference> result = new HashMap<>();

        // 1. Ingrédients inchangés depuis la tentative précédente : on garde la même référence.
        for (String name : ingredients) {
            String code = known.get(TextNormalizer.normalize(name));
            if (code != null) {
                foods.findByCode(code).ifPresent(f -> result.put(name, f));
            }
        }
        List<String> todo = ingredients.stream().distinct().filter(n -> !result.containsKey(n)).toList();
        if (todo.isEmpty()) {
            return new Result(result, AiStats.NONE);
        }

        // 2. Les autres passent par le modèle, qui utilise l'outil searchFoods.
        AiStats stats = AiStats.NONE;
        long start = System.currentTimeMillis();
        try {
            // Réponse en texte simple « ingrédient => code » : avec une consigne de format JSON,
            // gemma4 avait tendance à répondre sans appeler l'outil.
            var response = nutrition.prompt()
                    .user(u -> u.text(Prompts.get("grounding-user"))
                            .param("dish", dish)
                            .param("ingredients", todo.stream().map(n -> "- " + n).collect(Collectors.joining("\n"))))
                    .call()
                    .chatResponse();
            stats = AiStats.of(response, start);
            for (Match match : parse(response.getResult().getOutput().getText())) {
                String ingredient = resolveName(match.ingredient(), todo);
                if (ingredient != null && !result.containsKey(ingredient) && !match.foodCode().isBlank()) {
                    foods.findByCode(match.foodCode()).ifPresent(f -> result.put(ingredient, f)); // code vérifié en base
                }
            }
        } catch (RuntimeException e) {
            log.warn("Ancrage IA indisponible, repli sur la recherche locale : {}", e.getMessage());
        }

        // 3. Repli sans IA : meilleur aliment générique (valeurs « tel que servi », fiables pour un plat).
        for (String name : todo) {
            if (!result.containsKey(name)) {
                foods.search(name, 3).stream()
                        .filter(f -> f.getSource() == FoodSource.GENERIC)
                        .findFirst()
                        .ifPresent(f -> result.put(name, f));
            }
        }
        return new Result(result, stats);
    }

    /** Lignes « ingrédient => code » de la réponse du modèle. */
    static List<Match> parse(String text) {
        if (text == null) {
            return List.of();
        }
        return text.lines().map(LINE::matcher).filter(Matcher::matches)
                .map(m -> new Match(m.group(1).replace("**", "").strip(),
                        m.group(2).equalsIgnoreCase("AUCUN") ? "" : m.group(2)))
                .toList();
    }

    /** Retrouve l'ingrédient demandé à partir du nom recopié (parfois légèrement modifié) par le modèle. */
    private static String resolveName(String returned, List<String> candidates) {
        String n = TextNormalizer.normalize(returned);
        return candidates.stream().filter(c -> TextNormalizer.normalize(c).equals(n)).findFirst()
                .orElseGet(() -> candidates.stream()
                        .filter(c -> TextNormalizer.normalize(c).contains(n) || n.contains(TextNormalizer.normalize(c)))
                        .findFirst().orElse(null));
    }
}
