package fr.epita.gitpushforce.itadaki.common;

/** Le modèle (Ollama) n'a pas répondu ou a produit une réponse inexploitable. */
public class AiUnavailableException extends RuntimeException {

    public AiUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
