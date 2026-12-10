package fr.epita.gitpushforce.itadaki.service.impl;

import java.util.List;
import java.util.Map;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.session.CreateSessionRequest;
import org.springframework.ai.session.SessionService;
import org.springframework.ai.session.advisor.SessionMemoryAdvisor;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.util.MimeTypeUtils;

import fr.epita.gitpushforce.itadaki.ai.Prompts;
import fr.epita.gitpushforce.itadaki.ai.output.PlateRecognition;
import fr.epita.gitpushforce.itadaki.dto.AiStats;
import fr.epita.gitpushforce.itadaki.exception.AiUnavailableException;
import fr.epita.gitpushforce.itadaki.service.PlateVisionService;
import fr.epita.gitpushforce.itadaki.util.CorrectionGuard;

import lombok.RequiredArgsConstructor;

/**
 * Étape « vision » : envoie la photo au modèle multimodal et récupère un {@link PlateRecognition}.
 *
 * <p>Chaque repas a sa propre session Spring AI (mémoire de conversation). Les ré-analyses se font
 * dans la même session : le modèle « se souvient » de la photo, de ses analyses précédentes et
 * de toutes les corrections de l'utilisateur.
 */
@Service
@RequiredArgsConstructor
public class PlateVisionServiceImpl implements PlateVisionService {

    @Qualifier("vision")
    private final ChatClient vision;
    private final SessionService sessions;

    @Override
    public void openSession(String sessionId) {
        sessions.findOrCreate(CreateSessionRequest.builder().id(sessionId).build());
    }

    /** Première analyse : image + consignes (+ indice éventuel de l'utilisateur). */
    @Override
    public Result recognize(String sessionId, byte[] jpeg, String hint) {
        String hintText = hint == null || hint.isBlank() ? "" : "Indice donné par l'utilisateur : « " + hint.strip() + " ».";
        return call(sessionId, Prompts.get("vision-initial"), Map.of("hint", hintText), jpeg);
    }

    /**
     * Ré-analyse après une correction. L'image n'est renvoyée que si la session ne la contient pas déjà :
     * sinon le modèle la retrouve dans l'historique de la conversation.
     */
    @Override
    public Result recognizeWithCorrection(String sessionId, byte[] jpeg, Map<String, Object> params) {
        return call(sessionId, Prompts.get("vision-correction"), params, sessionHasImage(sessionId) ? null : jpeg);
    }

    /** Relance quand la ré-analyse ne respecte pas les corrections (voir {@link CorrectionGuard}). */
    @Override
    public Result retry(String sessionId, String problems, String constraints) {
        return call(sessionId, Prompts.get("vision-retry"), Map.of("problems", problems, "constraints", constraints), null);
    }

    /** Messages de la session (affichés dans l'onglet « mémoire de l'IA »). */
    @Override
    public List<Message> conversation(String sessionId) {
        return sessions.getMessages(sessionId);
    }

    /** Ajoute un message à la mémoire sans appeler le modèle (ex. : correction faite à la main). */
    @Override
    public void note(String sessionId, String text) {
        sessions.appendMessage(sessionId, new UserMessage(text));
    }

    @Override
    public void deleteSession(String sessionId) {
        sessions.delete(sessionId);
    }

    private boolean sessionHasImage(String sessionId) {
        return conversation(sessionId).stream().anyMatch(m -> m instanceof UserMessage u && !u.getMedia().isEmpty());
    }

    private Result call(String sessionId, Resource template, Map<String, Object> params, byte[] jpeg) {
        long start = System.currentTimeMillis();
        try {
            var response = vision.prompt()
                    .user(u -> {
                        u.text(template).params(params);
                        if (jpeg != null) {
                            u.media(MimeTypeUtils.IMAGE_JPEG, new ByteArrayResource(jpeg)); // entrée multimodale
                        }
                    })
                    // L'advisor de mémoire sait ainsi quelle session charger et compléter
                    .advisors(a -> a.param(SessionMemoryAdvisor.SESSION_ID_CONTEXT_KEY, sessionId))
                    .call()
                    // Sortie structurée : Spring AI ajoute le schéma JSON au prompt et convertit la réponse en record
                    .responseEntity(PlateRecognition.class);
            if (response.entity() == null) {
                throw new AiUnavailableException("Le modèle n'a pas renvoyé d'analyse exploitable", null);
            }
            return new Result(response.entity(), AiStats.of(response.response(), start));
        } catch (AiUnavailableException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new AiUnavailableException("Analyse de la photo impossible (Ollama démarré ? modèle installé ?) : "
                    + e.getMessage(), e);
        }
    }
}
