package fr.epita.gitpushforce.itadaki.insight;

import java.time.LocalDate;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import fr.epita.gitpushforce.itadaki.ai.Prompts;
import fr.epita.gitpushforce.itadaki.ai.output.HealthInsights;
import fr.epita.gitpushforce.itadaki.common.AiUnavailableException;
import fr.epita.gitpushforce.itadaki.profile.ProfileService;
import fr.epita.gitpushforce.itadaki.tracking.StatsService;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

/**
 * Bilan et conseils d'habitudes saines générés par l'IA à partir des vraies données de l'utilisateur
 * (profil, statistiques, repas), en sortie structurée vers le record {@link HealthInsights}.
 */
@Service
@RequiredArgsConstructor
public class InsightService {

    public record InsightsResponse(LocalDate from, LocalDate to, int mealCount, HealthInsights insights) {
    }

    @Qualifier("assistant")
    private final ChatClient assistant;
    private final StatsService stats;
    private final ProfileService profiles;
    private final JsonMapper json;

    /** Cache : on ne régénère les conseils que si les données ont changé (un appel IA prend plusieurs secondes). */
    private final Map<String, InsightsResponse> cache = new ConcurrentHashMap<>();

    public InsightsResponse insights(int days, boolean refresh) {
        LocalDate to = LocalDate.now();
        LocalDate from = to.minusDays(days - 1L);
        var meals = stats.mealBriefs(from, to);
        String profile = json.writeValueAsString(profiles.get());
        String key = from + "|" + meals + "|" + profile;
        if (!refresh && cache.containsKey(key)) {
            return cache.get(key);
        }
        try {
            // Les données sont passées au modèle en JSON : il les lit très bien, pas besoin de les mettre en forme.
            HealthInsights insights = assistant.prompt()
                    .user(u -> u.text(Prompts.get("insights"))
                            .param("days", days)
                            .param("profile", profile)
                            .param("stats", json.writeValueAsString(stats.summary(from, to)))
                            .param("meals", meals.isEmpty() ? "Aucun repas enregistré." : json.writeValueAsString(meals)))
                    .call()
                    .entity(HealthInsights.class);
            var response = new InsightsResponse(from, to, meals.size(), insights);
            cache.put(key, response);
            return response;
        } catch (RuntimeException e) {
            throw new AiUnavailableException("Génération des conseils impossible : " + e.getMessage(), e);
        }
    }
}
