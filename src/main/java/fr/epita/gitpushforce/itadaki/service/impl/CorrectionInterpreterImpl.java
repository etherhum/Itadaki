package fr.epita.gitpushforce.itadaki.service.impl;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import fr.epita.gitpushforce.itadaki.ai.Prompts;
import fr.epita.gitpushforce.itadaki.ai.output.CorrectionIntent;
import fr.epita.gitpushforce.itadaki.dto.AiStats;
import fr.epita.gitpushforce.itadaki.service.CorrectionInterpreter;

import lombok.RequiredArgsConstructor;

/**
 * Étape 1 d'une correction : transforme la phrase libre (« ce n'est pas du riz, c'est du quinoa »)
 * en {@link CorrectionIntent} structuré (remplacements, ajouts, retraits, portions).
 * Appel texte rapide, sans image. La correction devient vérifiable et rejouable aux tentatives suivantes.
 */
@Service
@RequiredArgsConstructor
public class CorrectionInterpreterImpl implements CorrectionInterpreter {

    private static final Logger log = LoggerFactory.getLogger(CorrectionInterpreter.class);

    @Qualifier("assistant")
    private final ChatClient assistant;

    @Override
    public Result interpret(String currentAnalysis, String feedback) {
        long start = System.currentTimeMillis();
        try {
            var response = assistant.prompt()
                    .user(u -> u.text(Prompts.get("correction-interpret"))
                            .param("current", currentAnalysis)
                            .param("feedback", feedback))
                    .call()
                    .responseEntity(CorrectionIntent.class);
            if (response.entity() != null) {
                return new Result(response.entity(), AiStats.of(response.response(), start));
            }
        } catch (RuntimeException e) {
            log.warn("Interprétation de la correction impossible, on garde le texte brut : {}", e.getMessage());
        }
        // Repli : la phrase brute de l'utilisateur sert directement de contrainte à l'étape vision.
        var raw = new CorrectionIntent("Correction prise en compte : " + feedback, "", List.of(), List.of(),
                List.of(), List.of(), feedback);
        return new Result(raw, AiStats.NONE);
    }
}
