package fr.epita.gitpushforce.itadaki.exception;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ExceptionMessagesTest {

    @Test
    void notFoodMessageWithoutDescription() {
        assertThat(new NotFoodException(null).getMessage()).isEqualTo("Aucun plat détecté sur la photo.");
        assertThat(new NotFoodException(" ").getMessage()).isEqualTo("Aucun plat détecté sur la photo.");
    }

    @Test
    void notFoundMessageNamesTheResource() {
        assertThat(new NotFoundException("Aliment", "gen-riz").getMessage()).isEqualTo("Aliment introuvable : gen-riz");
    }

    @Test
    void aiUnavailableKeepsItsCause() {
        var cause = new RuntimeException("boom");
        assertThat(new AiUnavailableException("KO", cause).getCause()).isSameAs(cause);
    }
}
