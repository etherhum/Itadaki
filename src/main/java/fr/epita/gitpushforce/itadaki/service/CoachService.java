package fr.epita.gitpushforce.itadaki.service;

import java.util.List;

import fr.epita.gitpushforce.itadaki.ai.tool.HistoryTools;

/**
 * Coach nutrition en chat. Deux briques Spring AI :
 * <ul>
 * <li>mémoire de session (une seule session « coach », persistée en base) : il se souvient de la conversation ;</li>
 * <li>tool calling ({@code HistoryTools}) : il va lire lui-même les repas et objectifs de l'utilisateur.</li>
 * </ul>
 */
public interface CoachService {

    /**
     * Un message du fil. {@code text} est le texte brut (tel que stocké en session) ;
     * {@code html} est le rendu Markdown des réponses du coach, {@code null} pour les messages de l'utilisateur.
     */
    record ChatMessage(String role, String text, String html) {
    }

    ChatMessage chat(String message);

    /** Messages de la conversation, sans les appels d'outils internes. */
    List<ChatMessage> history();

    void reset();
}
