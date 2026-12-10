package fr.epita.gitpushforce.itadaki.service;

import java.time.LocalDate;

import fr.epita.gitpushforce.itadaki.ai.output.HealthInsights;

/**
 * Bilan et conseils d'habitudes saines générés par l'IA à partir des vraies données de l'utilisateur
 * (profil, statistiques, repas), en sortie structurée vers le record {@link HealthInsights}.
 */
public interface InsightService {

    record InsightsResponse(LocalDate from, LocalDate to, int mealCount, HealthInsights insights) {
    }

    InsightsResponse insights(int days, boolean refresh);
}
