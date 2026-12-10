package fr.epita.gitpushforce.itadaki.ai.advisor;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.core.Ordered;

import fr.epita.gitpushforce.itadaki.support.FakeChatModel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AiCallMetricsAdvisorTest {

    @Test
    void theAnswerPassesThroughUnchanged() {
        var model = FakeChatModel.replying("Bonjour");
        var client = ChatClient.builder(model).defaultAdvisors(new AiCallMetricsAdvisor("test")).build();

        assertThat(client.prompt().user("salut").call().content()).isEqualTo("Bonjour");
        assertThat(model.prompts).hasSize(1);
    }

    @Test
    void aResponseWithoutChatContentIsTolerated() {
        var advisor = new AiCallMetricsAdvisor("test");
        var chain = mock(CallAdvisorChain.class);
        var response = ChatClientResponse.builder().chatResponse(null).build();
        when(chain.nextCall(any())).thenReturn(response);

        var result = advisor.adviseCall(mock(ChatClientRequest.class), chain);

        assertThat(result).isSameAs(response);
        verify(chain).nextCall(any());
    }

    @Test
    void nameMentionsTheRoleAndItRunsRightBeforeTheModel() {
        var advisor = new AiCallMetricsAdvisor("vision");
        assertThat(advisor.getName()).isEqualTo("AiCallMetricsAdvisor(vision)");
        assertThat(advisor.getOrder()).isEqualTo(Ordered.LOWEST_PRECEDENCE - 100);
    }
}
