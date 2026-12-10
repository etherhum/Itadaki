package fr.epita.gitpushforce.itadaki.service.impl;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.content.Media;
import org.springframework.ai.session.CreateSessionRequest;
import org.springframework.ai.session.SessionService;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.util.MimeTypeUtils;

import fr.epita.gitpushforce.itadaki.exception.AiUnavailableException;
import fr.epita.gitpushforce.itadaki.support.FakeChatModel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PlateVisionServiceImplTest {

    private static final byte[] JPEG = { 1, 2, 3 };
    private static final String KEBAB = """
            {"containsFood":true,"dishName":"Kebab","description":"Un kebab avec des frites","cuisine":"turque",
             "confidence":0.8,"ingredients":[{"name":"pain pita","grams":80,"kcalPer100g":270,"proteinsPer100g":9,
             "carbsPer100g":55,"fatPer100g":1,"fiberPer100g":2,"confidence":0.9}],"alternatives":["Dürüm"],
             "changeSummary":""}""";

    private final SessionService sessions = mock(SessionService.class);

    private PlateVisionServiceImpl service(FakeChatModel model) {
        return new PlateVisionServiceImpl(ChatClient.builder(model).build(), sessions);
    }

    private static UserMessage withImage() {
        return UserMessage.builder().text("photo")
                .media(new Media(MimeTypeUtils.IMAGE_JPEG, new ByteArrayResource(JPEG))).build();
    }

    @Test
    void recognizeSendsThePhotoAndParsesTheStructuredAnswer() {
        var model = FakeChatModel.replying(KEBAB);

        var result = service(model).recognize("meal-1", JPEG, null);

        assertThat(result.recognition().dishName()).isEqualTo("Kebab");
        assertThat(result.recognition().ingredients()).singleElement().satisfies(i -> {
            assertThat(i.name()).isEqualTo("pain pita");
            assertThat(i.grams()).isEqualTo(80);
        });
        assertThat(result.recognition().alternatives()).containsExactly("Dürüm");
        assertThat(model.lastUserMessage().getMedia()).hasSize(1); // entrée multimodale
        assertThat(model.lastUserMessage().getMedia().getFirst().getMimeType()).isEqualTo(MimeTypeUtils.IMAGE_JPEG);
        assertThat(result.stats().model()).isEqualTo(FakeChatModel.MODEL);
        assertThat(result.stats().promptTokens()).isEqualTo(12);
        assertThat(result.stats().completionTokens()).isEqualTo(7);
    }

    @Test
    void theUserHintIsPutInThePrompt() {
        var model = FakeChatModel.replying(KEBAB);

        service(model).recognize("meal-1", JPEG, "  c'est libanais ");
        assertThat(model.lastUserText()).contains("Indice donné par l'utilisateur : « c'est libanais »");

        service(model).recognize("meal-1", JPEG, "   ");
        assertThat(model.lastUserText()).doesNotContain("Indice donné");
    }

    @Test
    void theJsonSchemaOfTheRecordIsSentToTheModel() {
        var model = FakeChatModel.replying(KEBAB);
        service(model).recognize("meal-1", JPEG, null);
        assertThat(model.lastUserText()).contains("dishName").contains("ingredients");
    }

    @Test
    void correctionSendsThePhotoOnlyWhenTheSessionDoesNotAlreadyHoldIt() {
        var model = FakeChatModel.replying(KEBAB);
        var service = service(model);
        var params = Map.<String, Object>of("feedback", "c'est un kebab", "understood", "Un kebab", "constraints",
                "1. kebab", "attempt", 1, "previous", "Plat : Burger");

        when(sessions.getMessages("meal-1")).thenReturn(List.of(new UserMessage("texte seul")));
        service.recognizeWithCorrection("meal-1", JPEG, params);
        assertThat(model.lastUserMessage().getMedia()).hasSize(1);
        assertThat(model.lastUserText()).contains("c'est un kebab");

        when(sessions.getMessages("meal-1")).thenReturn(List.of(withImage(), new AssistantMessage("{}")));
        service.recognizeWithCorrection("meal-1", JPEG, params);
        assertThat(model.lastUserMessage().getMedia()).isEmpty(); // le modèle la retrouve dans la mémoire
    }

    @Test
    void retryListsTheProblemsAndTheConstraints() {
        var model = FakeChatModel.replying(KEBAB);

        service(model).retry("meal-1", "- « kebab » doit apparaître", "1. Ce n'est pas un burger");

        assertThat(model.lastUserText()).contains("« kebab » doit apparaître").contains("Ce n'est pas un burger");
        assertThat(model.lastUserMessage().getMedia()).isEmpty();
    }

    @Test
    void modelFailureBecomesAnAiUnavailableException() {
        var model = FakeChatModel.replying(new IllegalStateException("connection refused"));

        assertThatThrownBy(() -> service(model).recognize("meal-1", JPEG, null))
                .isInstanceOf(AiUnavailableException.class)
                .hasMessageContaining("Ollama démarré").hasMessageContaining("connection refused");
    }

    @Test
    void sessionManagementIsDelegatedToSpringAi() {
        var service = service(FakeChatModel.replying(KEBAB));

        service.openSession("meal-1");
        verify(sessions).findOrCreate(any(CreateSessionRequest.class));

        service.note("meal-1", "J'ai corrigé à la main");
        verify(sessions).appendMessage(eq("meal-1"), any(UserMessage.class));

        service.deleteSession("meal-1");
        verify(sessions).delete("meal-1");

        when(sessions.getMessages("meal-1")).thenReturn(List.of(new UserMessage("a")));
        assertThat(service.conversation("meal-1")).hasSize(1);
    }
}
