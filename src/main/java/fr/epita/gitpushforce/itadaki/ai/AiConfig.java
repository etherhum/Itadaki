package fr.epita.gitpushforce.itadaki.ai;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.SimpleLoggerAdvisor;
import org.springframework.ai.chat.client.advisor.StructuredOutputValidationAdvisor;
import org.springframework.ai.ollama.api.OllamaChatOptions;
import org.springframework.ai.session.SessionService;
import org.springframework.ai.session.advisor.SessionMemoryAdvisor;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import fr.epita.gitpushforce.itadaki.ai.advisor.AiCallMetricsAdvisor;
import fr.epita.gitpushforce.itadaki.ai.output.PlateRecognition;
import fr.epita.gitpushforce.itadaki.ai.tool.FoodTools;
import fr.epita.gitpushforce.itadaki.ai.tool.HistoryTools;

/**
 * Un ChatClient par rôle, tous construits sur le même modèle Ollama (gemma4, {@code spring.ai.ollama.chat.model}).
 * Chaque rôle a son prompt système, sa température, ses outils et ses advisors :
 * <ul>
 * <li><b>vision</b> : lit la photo, répond en JSON, mémoire de session par repas ;</li>
 * <li><b>nutrition</b> : tool calling vers le référentiel Open Food Facts ;</li>
 * <li><b>assistant</b> : petites tâches texte (interpréter une correction, générer des conseils) ;</li>
 * <li><b>coach</b> : chat libre avec mémoire, outils sur l'historique de l'utilisateur.</li>
 * </ul>
 */
@Configuration(proxyBeanMethods = false)
class AiConfig {

    private static OllamaChatOptions.Builder options(double temperature) {
        return OllamaChatOptions.builder()
                .temperature(temperature) // bas = réponses stables, haut = plus créatif (coach)
                .numCtx(16384)            // taille du contexte : l'image + l'historique de la session doivent tenir
                .disableThinking();       // gemma4 sait « réfléchir », mais c'est beaucoup plus lent
    }

    /** Advisor de mémoire : recharge l'historique de la session avant l'appel et y ajoute la réponse après. */
    @Bean
    SessionMemoryAdvisor sessionMemoryAdvisor(SessionService sessionService) {
        return SessionMemoryAdvisor.builder(sessionService).build();
    }

    @Bean
    @Qualifier("vision")
    ChatClient visionChatClient(ChatClient.Builder builder, SessionMemoryAdvisor memory) {
        return builder.clone()
                .defaultOptions(options(0.1))
                .defaultSystem(Prompts.get("vision-system"))
                .defaultAdvisors(memory,
                        // Vérifie que le JSON respecte le schéma de PlateRecognition, sinon redemande au modèle (2 fois max)
                        StructuredOutputValidationAdvisor.builder().outputType(PlateRecognition.class)
                                .maxRepeatAttempts(2).build(),
                        new AiCallMetricsAdvisor("vision"))
                // Pas de SimpleLoggerAdvisor ici : il écrirait l'image encodée en base64 dans les logs.
                .build();
    }

    @Bean
    @Qualifier("nutrition")
    ChatClient nutritionChatClient(ChatClient.Builder builder, FoodTools foodTools) {
        return builder.clone()
                .defaultOptions(options(0.0))
                .defaultSystem(Prompts.get("grounding-system"))
                .defaultTools(foodTools) // le modèle peut appeler les méthodes @Tool de FoodTools
                .defaultAdvisors(new SimpleLoggerAdvisor(), new AiCallMetricsAdvisor("nutrition"))
                .build();
    }

    @Bean
    @Qualifier("assistant")
    ChatClient assistantChatClient(ChatClient.Builder builder) {
        return builder.clone()
                .defaultOptions(options(0.2))
                .defaultAdvisors(new SimpleLoggerAdvisor(), new AiCallMetricsAdvisor("assistant"))
                .build();
    }

    @Bean
    @Qualifier("coach")
    ChatClient coachChatClient(ChatClient.Builder builder, SessionMemoryAdvisor memory,
            FoodTools foodTools, HistoryTools historyTools) {
        return builder.clone()
                .defaultOptions(options(0.5))
                .defaultTools(historyTools, foodTools)
                .defaultAdvisors(memory, new SimpleLoggerAdvisor(), new AiCallMetricsAdvisor("coach"))
                .build();
    }
}
