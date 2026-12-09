package fr.epita.gitpushforce.itadaki.common;

import java.util.List;

import org.commonmark.Extension;
import org.commonmark.ext.gfm.tables.TablesExtension;
import org.commonmark.parser.Parser;
import org.commonmark.renderer.html.HtmlRenderer;
import org.springframework.stereotype.Component;

/**
 * Convertit le Markdown produit par le LLM (gras, listes, tableaux GFM) en HTML affichable.
 * Le texte vient d'un modèle : le HTML brut qu'il contiendrait est échappé et les URL dangereuses
 * ({@code javascript:}…) neutralisées, le résultat peut donc être injecté tel quel dans la page.
 */
@Component
public class MarkdownConverter {

    private final List<Extension> extensions = List.of(TablesExtension.create());

    private final Parser parser = Parser.builder()
            .extensions(extensions)
            .build();

    private final HtmlRenderer renderer = HtmlRenderer.builder()
            .extensions(extensions)
            .escapeHtml(true)
            .sanitizeUrls(true)
            .build();

    public String toHtml(String markdown) {
        return renderer.render(parser.parse(markdown == null ? "" : markdown));
    }
}
