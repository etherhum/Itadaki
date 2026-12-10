package fr.epita.gitpushforce.itadaki.service.impl;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.session.CreateSessionRequest;
import org.springframework.ai.session.SessionService;

import fr.epita.gitpushforce.itadaki.exception.AiUnavailableException;
import fr.epita.gitpushforce.itadaki.support.FakeChatModel;
import fr.epita.gitpushforce.itadaki.util.MarkdownConverter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CoachServiceImplTest {

    private final SessionService sessions = mock(SessionService.class);

    private CoachServiceImpl coach(FakeChatModel model) {
        return new CoachServiceImpl(ChatClient.builder(model).build(), sessions, new MarkdownConverter());
    }

    @Test
    void theAnswerIsReturnedAsTextAndAsSafeHtml() {
        var model = FakeChatModel.replying("Hier tu as mangé **1 800 kcal**.\n\n- bien\n- continue");

        var reply = coach(model).chat("combien de calories hier ?");

        assertThat(reply.role()).isEqualTo("assistant");
        assertThat(reply.text()).contains("1 800 kcal");
        assertThat(reply.html()).contains("<strong>1 800 kcal</strong>").contains("<li>bien</li>");
        assertThat(model.lastUserText()).isEqualTo("combien de calories hier ?");
        verify(sessions).findOrCreate(any(CreateSessionRequest.class));
    }

    @Test
    void theSystemPromptGivesTodayAndYesterdayToTheModel() {
        var model = FakeChatModel.replying("ok");

        coach(model).chat("salut");

        var today = java.time.LocalDate.now();
        assertThat(model.lastSystemText()).contains(today.toString()).contains(today.minusDays(1).toString());
    }

    @Test
    void htmlInTheModelAnswerIsEscaped() {
        var reply = coach(FakeChatModel.replying("<script>alert(1)</script>")).chat("x");
        assertThat(reply.html()).doesNotContain("<script>");
    }

    @Test
    void aFailingModelBecomesAnAiUnavailableException() {
        var model = FakeChatModel.replying(new IllegalStateException("timeout"));

        assertThatThrownBy(() -> coach(model).chat("x")).isInstanceOf(AiUnavailableException.class)
                .hasMessageContaining("Le coach ne répond pas").hasMessageContaining("timeout");
    }

    @Test
    void historyKeepsOnlyUserAndAssistantTextMessages() {
        when(sessions.getMessages("coach")).thenReturn(List.of(
                new UserMessage("combien hier ?"),
                AssistantMessage.builder().content("").build(),                 // appel d'outil : pas de texte
                ToolResponseMessage.builder().responses(List.of()).build(),
                new AssistantMessage("**1 800 kcal**")));

        var history = coach(FakeChatModel.replying("x")).history();

        assertThat(history).extracting(m -> m.role()).containsExactly("user", "assistant");
        assertThat(history.get(0).html()).isNull(); // pas de rendu pour les messages de l'utilisateur
        assertThat(history.get(1).html()).contains("<strong>1 800 kcal</strong>");
    }

    @Test
    void resetDeletesTheCoachSession() {
        coach(FakeChatModel.replying("x")).reset();
        verify(sessions).delete("coach");
    }
}
