package fr.epita.gitpushforce.itadaki.util;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TextNormalizerTest {

    @Test
    void removesAccentsCaseAndPunctuation() {
        assertThat(TextNormalizer.normalize("Crème Brûlée !")).isEqualTo("creme brulee");
    }

    @Test
    void collapsesSeparatorsAndTrims() {
        assertThat(TextNormalizer.normalize("  riz,   blanc--cuit  ")).isEqualTo("riz blanc cuit");
    }

    @Test
    void nullAndBlankGiveEmptyString() {
        assertThat(TextNormalizer.normalize(null)).isEmpty();
        assertThat(TextNormalizer.normalize("   ")).isEmpty();
    }

    @Test
    void keepsDigits() {
        assertThat(TextNormalizer.normalize("Yaourt 0%")).isEqualTo("yaourt 0");
    }
}
