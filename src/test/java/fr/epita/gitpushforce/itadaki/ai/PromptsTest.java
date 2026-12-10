package fr.epita.gitpushforce.itadaki.ai;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class PromptsTest {

    @ParameterizedTest
    @ValueSource(strings = { "vision-system", "vision-initial", "vision-correction", "vision-retry", "correction-interpret",
            "grounding-system", "grounding-user", "insights", "coach-system" })
    void everyPromptTemplateExistsAndIsNotEmpty(String name) throws IOException {
        var resource = Prompts.get(name);
        assertThat(resource.exists()).as(name).isTrue();
        assertThat(resource.getContentAsString(StandardCharsets.UTF_8)).isNotBlank();
    }
}
