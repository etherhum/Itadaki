package fr.epita.gitpushforce.itadaki.support;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.metadata.ChatResponseMetadata;
import org.springframework.ai.chat.metadata.DefaultUsage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;

/**
 * Faux modèle de langage pour les tests : renvoie des réponses prévues à l'avance et garde les prompts reçus.
 * Un vrai {@code ChatClient} peut être construit dessus : les templates, la sortie structurée et les
 * conversions de Spring AI sont alors exercés pour de vrai, sans Ollama.
 *
 * <p>Chaque réponse est un texte, ou une {@link RuntimeException} à lever. La dernière réponse est répétée.
 */
public class FakeChatModel implements ChatModel {

    public static final String MODEL = "fake-model";

    public final List<Prompt> prompts = new ArrayList<>();
    private final Deque<Object> replies = new ArrayDeque<>();

    private FakeChatModel(Object... replies) {
        this.replies.addAll(List.of(replies));
    }

    public static FakeChatModel replying(Object... replies) {
        return new FakeChatModel(replies);
    }

    @Override
    public ChatResponse call(Prompt prompt) {
        prompts.add(prompt);
        Object reply = replies.size() > 1 ? replies.poll() : replies.peek();
        if (reply instanceof RuntimeException e) {
            throw e;
        }
        return ChatResponse.builder()
                .generations(List.of(new Generation(new AssistantMessage(String.valueOf(reply)))))
                .metadata(ChatResponseMetadata.builder().model(MODEL).usage(new DefaultUsage(12, 7)).build())
                .build();
    }

    /** Dernier message utilisateur reçu par le modèle. */
    public UserMessage lastUserMessage() {
        List<Message> messages = prompts.getLast().getInstructions();
        return (UserMessage) messages.stream().filter(UserMessage.class::isInstance).reduce((a, b) -> b).orElseThrow();
    }

    public String lastUserText() {
        return lastUserMessage().getText();
    }

    public String lastSystemText() {
        return prompts.getLast().getInstructions().stream()
                .filter(m -> m.getMessageType() == org.springframework.ai.chat.messages.MessageType.SYSTEM)
                .map(Message::getText).findFirst().orElse(null);
    }
}
