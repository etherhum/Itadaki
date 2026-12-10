package fr.epita.gitpushforce.itadaki.service;

import java.util.List;
import java.util.Map;

import org.springframework.ai.chat.messages.Message;

import fr.epita.gitpushforce.itadaki.ai.output.PlateRecognition;
import fr.epita.gitpushforce.itadaki.dto.AiStats;
import fr.epita.gitpushforce.itadaki.util.CorrectionGuard;

/**
 * Étape « vision » : envoie la photo au modèle multimodal et récupère un {@link PlateRecognition}.
 *
 * <p>Chaque repas a sa propre session Spring AI (mémoire de conversation). Les ré-analyses se font
 * dans la même session : le modèle « se souvient » de la photo, de ses analyses précédentes et
 * de toutes les corrections de l'utilisateur.
 */
public interface PlateVisionService {

    record Result(PlateRecognition recognition, AiStats stats) {
    }

    void openSession(String sessionId);

    /** Première analyse : image + consignes (+ indice éventuel de l'utilisateur). */
    Result recognize(String sessionId, byte[] jpeg, String hint);

    /**
     * Ré-analyse après une correction. L'image n'est renvoyée que si la session ne la contient pas déjà :
     * sinon le modèle la retrouve dans l'historique de la conversation.
     */
    Result recognizeWithCorrection(String sessionId, byte[] jpeg, Map<String, Object> params);

    /** Relance quand la ré-analyse ne respecte pas les corrections (voir {@link CorrectionGuard}). */
    Result retry(String sessionId, String problems, String constraints);

    /** Messages de la session (affichés dans l'onglet « mémoire de l'IA »). */
    List<Message> conversation(String sessionId);

    /** Ajoute un message à la mémoire sans appeler le modèle (ex. : correction faite à la main). */
    void note(String sessionId, String text);

    void deleteSession(String sessionId);
}
