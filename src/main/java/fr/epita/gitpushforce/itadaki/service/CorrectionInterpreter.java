package fr.epita.gitpushforce.itadaki.service;

import fr.epita.gitpushforce.itadaki.ai.output.CorrectionIntent;
import fr.epita.gitpushforce.itadaki.dto.AiStats;

/**
 * Étape 1 d'une correction : transforme la phrase libre (« ce n'est pas du riz, c'est du quinoa »)
 * en {@link CorrectionIntent} structuré (remplacements, ajouts, retraits, portions).
 * Appel texte rapide, sans image. La correction devient vérifiable et rejouable aux tentatives suivantes.
 */
public interface CorrectionInterpreter {

    record Result(CorrectionIntent intent, AiStats stats) {
    }

    Result interpret(String currentAnalysis, String feedback);
}
