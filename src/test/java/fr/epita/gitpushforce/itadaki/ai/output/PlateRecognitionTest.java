package fr.epita.gitpushforce.itadaki.ai.output;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PlateRecognitionTest {

    @Test
    void missingListsBecomeEmpty() {
        var rec = new PlateRecognition(true, "Poke bowl", "", "japonaise", 0.9, null, null, "");
        assertThat(rec.ingredients()).isEmpty();
        assertThat(rec.alternatives()).isEmpty();
    }
}
