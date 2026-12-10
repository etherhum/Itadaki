package fr.epita.gitpushforce.itadaki.service.impl;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.session.CreateSessionRequest;
import org.springframework.ai.session.SessionService;
import org.springframework.ai.session.advisor.SessionMemoryAdvisor;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import fr.epita.gitpushforce.itadaki.ai.Prompts;
import fr.epita.gitpushforce.itadaki.ai.tool.HistoryTools;
import fr.epita.gitpushforce.itadaki.exception.AiUnavailableException;
import fr.epita.gitpushforce.itadaki.service.CoachService;
import fr.epita.gitpushforce.itadaki.util.MarkdownConverter;

import lombok.RequiredArgsConstructor;

/**
 * Coach nutrition en chat. Deux briques Spring AI :
 * <ul>
 * <li>mémoire de session (une seule session « coach », persistée en base) : il se souvient de la conversation ;</li>
 * <li>tool calling ({@code HistoryTools}) : il va lire lui-même les repas et objectifs de l'utilisateur.</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
public class CoachServiceImpl implements CoachService {

    private static final String SESSION_ID = "coach";

    @Qualifier("coach")
    private final ChatClient coach;
    private final SessionService sessions;
    private final MarkdownConverter markdown;

    @Override
    public ChatMessage chat(String message) {
        sessions.findOrCreate(CreateSessionRequest.builder().id(SESSION_ID).build());
        // Le modèle ne sait pas calculer les dates : on lui donne aujourd'hui et hier tout prêts.
        var format = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy (yyyy-MM-dd)", Locale.FRENCH);
        String today = LocalDate.now().format(format) + ", hier : " + LocalDate.now().minusDays(1).format(format);
        try {
            String reply = coach.prompt()
                    .system(s -> s.text(Prompts.get("coach-system")).param("today", today))
                    .user(message)
                    .advisors(a -> a.param(SessionMemoryAdvisor.SESSION_ID_CONTEXT_KEY, SESSION_ID))
                    .call()
                    .content();
            return assistant(reply);
        } catch (RuntimeException e) {
            throw new AiUnavailableException("Le coach ne répond pas : " + e.getMessage(), e);
        }
    }

    /** Messages de la conversation, sans les appels d'outils internes. */
    @Override
    public List<ChatMessage> history() {
        sessions.findOrCreate(CreateSessionRequest.builder().id(SESSION_ID).build());
        return sessions.getMessages(SESSION_ID).stream()
                .filter(m -> m.getMessageType() == MessageType.USER || m.getMessageType() == MessageType.ASSISTANT)
                .filter(m -> m.getText() != null && !m.getText().isBlank())
                .map(m -> m.getMessageType() == MessageType.USER
                        ? new ChatMessage("user", m.getText(), null)
                        : assistant(m.getText()))
                .toList();
    }

    private ChatMessage assistant(String reply) {
        return new ChatMessage("assistant", reply, markdown.toHtml(reply));
    }

    @Override
    public void reset() {
        sessions.findOrCreate(CreateSessionRequest.builder().id(SESSION_ID).build());
        sessions.delete(SESSION_ID);
    }
}
