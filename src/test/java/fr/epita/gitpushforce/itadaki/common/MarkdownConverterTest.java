package fr.epita.gitpushforce.itadaki.common;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class MarkdownConverterTest {

    private final MarkdownConverter converter = new MarkdownConverter();

    @Test
    void rendersBoldListsAndTables() {
        String html = converter.toHtml("""
                **Protéines** : 80 g

                - riz
                - poulet

                | Repas | kcal |
                |-------|------|
                | Midi  | 650  |
                """);

        assertThat(html).contains("<strong>Protéines</strong>", "<li>riz</li>", "<table>", "<td>650</td>");
    }

    @Test
    void escapesRawHtmlAndUnsafeLinks() {
        String html = converter.toHtml("<script>alert(1)</script> [x](javascript:alert%281%29)");

        assertThat(html).doesNotContain("<script>").contains("&lt;script&gt;").doesNotContain("href=\"javascript:");
    }

    @Test
    void handlesNull() {
        assertThat(converter.toHtml(null)).isEmpty();
    }
}
