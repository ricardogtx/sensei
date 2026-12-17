package dev.sensei.render;

import java.util.List;
import org.commonmark.Extension;
import org.commonmark.ext.gfm.tables.TablesExtension;
import org.commonmark.parser.Parser;
import org.commonmark.renderer.html.HtmlRenderer;
import org.owasp.html.HtmlPolicyBuilder;
import org.owasp.html.PolicyFactory;
import org.owasp.html.Sanitizers;
import org.springframework.stereotype.Component;

/**
 * Turns model-written Markdown into HTML that is safe to show. Two layers:
 * raw HTML in the Markdown is escaped by the parser, and the result is passed through the
 * OWASP sanitizer (allow-list of harmless tags; no scripts, styles, event handlers or iframes).
 * Together with the CSP this means teacher output can never execute in the browser.
 *
 * @author ricardogtx
 */
@Component("markdown")
public class MarkdownRenderer {

    private static final List<Extension> EXTENSIONS = List.of(TablesExtension.create());

    private static final PolicyFactory POLICY = Sanitizers.FORMATTING
            .and(Sanitizers.BLOCKS)
            .and(Sanitizers.TABLES)
            .and(new HtmlPolicyBuilder()
                    .allowElements("pre", "code", "hr", "br", "del", "s", "sup", "sub")
                    .allowElements("a")
                    .allowStandardUrlProtocols()
                    .allowAttributes("href").onElements("a")
                    .requireRelsOnLinks("noopener", "noreferrer", "nofollow")
                    .allowAttributes("target").matching(false, "_blank").onElements("a")
                    .toFactory());

    private final Parser parser = Parser.builder().extensions(EXTENSIONS).build();
    private final HtmlRenderer renderer = HtmlRenderer.builder()
            .extensions(EXTENSIONS)
            .escapeHtml(true)
            .sanitizeUrls(true)
            .build();

    public String toSafeHtml(String markdown) {
        if (markdown == null || markdown.isBlank()) {
            return "";
        }
        String html = renderer.render(parser.parse(markdown));
        return colorEmoji(POLICY.sanitize(html));
    }

    /**
     * ❌ also has a plain text glyph in common fonts (e.g. Ubuntu, DejaVu), so browsers may draw it as a flat "x".
     * Wrapping it in a constant span lets the CSS force the colour emoji font. Runs after sanitizing and only
     * inserts a fixed string, so it cannot introduce markup from the model.
     */
    static String colorEmoji(String safeHtml) {
        return safeHtml.replace("❌\uFE0F", "❌").replace("❌", "<span class=\"emoji\">❌</span>");
    }
}
