package fr.epita.gitpushforce.itadaki.ai.advisor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.CallAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.core.Ordered;

import lombok.RequiredArgsConstructor;

/**
 * Advisor maison : il entoure chaque appel au modèle (comme un filtre HTTP) pour journaliser
 * la durée et les tokens consommés. En DEBUG, il journalise aussi la réponse brute du modèle.
 */
@RequiredArgsConstructor
public class AiCallMetricsAdvisor implements CallAdvisor {

    private static final Logger log = LoggerFactory.getLogger(AiCallMetricsAdvisor.class);

    private final String role;

    @Override
    public ChatClientResponse adviseCall(ChatClientRequest request, CallAdvisorChain chain) {
        long start = System.currentTimeMillis();
        ChatClientResponse response = chain.nextCall(request); // appel des advisors suivants, puis du modèle
        long ms = System.currentTimeMillis() - start;

        var chat = response.chatResponse();
        if (chat != null) {
            var usage = chat.getMetadata().getUsage();
            log.info("[IA:{}] modèle={} durée={} ms tokens entrée={} sortie={}", role, chat.getMetadata().getModel(),
                    ms, usage.getPromptTokens(), usage.getCompletionTokens());
            if (chat.getResult() != null) {
                log.debug("[IA:{}] réponse : {}", role, chat.getResult().getOutput().getText());
            }
        }
        return response;
    }

    @Override
    public String getName() {
        return "AiCallMetricsAdvisor(" + role + ")";
    }

    @Override
    public int getOrder() {
        // Dernier advisor avant le modèle : on mesure le temps d'inférence seul.
        return Ordered.LOWEST_PRECEDENCE - 100;
    }
}
