package fr.epita.gitpushforce.itadaki.service.impl;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;

import fr.epita.gitpushforce.itadaki.support.FakeChatModel;

import static org.assertj.core.api.Assertions.assertThat;

class CorrectionInterpreterImplTest {

    private static CorrectionInterpreterImpl interpreter(FakeChatModel model) {
        return new CorrectionInterpreterImpl(ChatClient.builder(model).build());
    }

    @Test
    void theSentenceBecomesAStructuredIntent() {
        var model = FakeChatModel.replying("""
                {"understood":"Le riz est en fait du quinoa","dishName":"","replacements":[{"from":"riz","to":"quinoa"}],
                 "added":[],"removed":["fromage"],"portions":[{"ingredient":"poulet","grams":0,"description":"deux fois moins"}],
                 "otherInstructions":""}""");

        var result = interpreter(model).interpret("Plat : Bowl\n- riz : 150 g", "ce n'est pas du riz, c'est du quinoa");

        var intent = result.intent();
        assertThat(intent.understood()).isEqualTo("Le riz est en fait du quinoa");
        assertThat(intent.replacements()).singleElement().satisfies(r -> {
            assertThat(r.from()).isEqualTo("riz");
            assertThat(r.to()).isEqualTo("quinoa");
        });
        assertThat(intent.removed()).containsExactly("fromage");
        assertThat(intent.portions().getFirst().description()).isEqualTo("deux fois moins");
        assertThat(result.stats().model()).isEqualTo(FakeChatModel.MODEL);
        // la phrase de l'utilisateur et l'analyse courante sont bien dans le prompt
        assertThat(model.lastUserText()).contains("ce n'est pas du riz, c'est du quinoa").contains("riz : 150 g");
    }

    @Test
    void missingListsInTheAnswerAreTolerated() {
        var result = interpreter(FakeChatModel.replying("{\"understood\":\"Sans fromage\",\"removed\":[\"fromage\"]}"))
                .interpret("Plat : X", "pas de fromage");

        assertThat(result.intent().removed()).containsExactly("fromage");
        assertThat(result.intent().added()).isEmpty();
        assertThat(result.intent().replacements()).isEmpty();
    }

    @Test
    void whenTheModelFailsTheRawSentenceIsKeptAsAConstraint() {
        var result = interpreter(FakeChatModel.replying(new IllegalStateException("Ollama arrêté")))
                .interpret("Plat : X", "la portion est deux fois plus petite");

        assertThat(result.intent().understood()).contains("la portion est deux fois plus petite");
        assertThat(result.intent().otherInstructions()).isEqualTo("la portion est deux fois plus petite");
        assertThat(result.intent().asConstraints()).containsExactly("la portion est deux fois plus petite");
        assertThat(result.stats().durationMs()).isZero();
    }
}
