package fr.epita.gitpushforce.itadaki.dto;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AiStatsTest {

    @Test
    void plusAddsDurationsAndTokensAndKeepsTheModel() {
        var total = new AiStats("gemma4", 1000, 200, 50).plus(new AiStats(null, 500, 100, 25));
        assertThat(total).isEqualTo(new AiStats("gemma4", 1500, 300, 75));
    }

    @Test
    void plusTakesTheOtherModelWhenOursIsMissing() {
        assertThat(AiStats.NONE.plus(new AiStats("gemma4", 10, 1, 1)).model()).isEqualTo("gemma4");
    }

    @Test
    void noneIsNeutral() {
        var s = new AiStats("gemma4", 42, 7, 3);
        assertThat(s.plus(AiStats.NONE)).isEqualTo(s);
    }
}
