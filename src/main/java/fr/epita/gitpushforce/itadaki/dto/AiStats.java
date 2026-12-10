package fr.epita.gitpushforce.itadaki.dto;

import org.springframework.ai.chat.model.ChatResponse;

/** Coût IA d'une tentative, affiché dans l'interface : modèle, durée cumulée, tokens. */
public record AiStats(String model, long durationMs, int promptTokens, int completionTokens) {

    public static final AiStats NONE = new AiStats(null, 0, 0, 0);

    /** Statistiques d'un appel, lues dans les métadonnées de la réponse Spring AI. */
    public static AiStats of(ChatResponse response, long startMillis) {
        var metadata = response.getMetadata();
        var usage = metadata.getUsage();
        return new AiStats(metadata.getModel(), System.currentTimeMillis() - startMillis,
                usage.getPromptTokens() == null ? 0 : usage.getPromptTokens(),
                usage.getCompletionTokens() == null ? 0 : usage.getCompletionTokens());
    }

    /** Une tentative = plusieurs appels IA : on additionne. */
    public AiStats plus(AiStats o) {
        return new AiStats(model != null ? model : o.model, durationMs + o.durationMs,
                promptTokens + o.promptTokens, completionTokens + o.completionTokens);
    }
}
