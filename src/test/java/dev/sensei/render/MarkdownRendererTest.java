package dev.sensei.render;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;

class MarkdownRendererTest {

    final MarkdownRenderer renderer = new MarkdownRenderer();

    @ParameterizedTest
    @ValueSource(strings = {
            "<script>alert(1)</script>", "<img src=x onerror=alert(1)>", "[click](javascript:alert(1))",
            "<iframe src=https://evil></iframe>", "<a href=\"javascript:alert(1)\">x</a>",
            "<svg onload=alert(1)>", "<style>body{display:none}</style>", "![x](javascript:alert(1))"})
    void neverProducesExecutableHtml(String attack) {
        String html = renderer.toSafeHtml(attack).toLowerCase();
        // Escaped text such as "&lt;script&gt;" is harmless; what must never appear is a live tag or attribute.
        assertThat(html).doesNotContain("<script", "<iframe", "<style", "<svg", "<img", "href=\"javascript", "src=\"javascript");
        assertThat(html).doesNotContainPattern("<[^>]+\\son[a-z]+\\s*=");
    }

    @Test
    void keepsFormattingAndSafeLinks() {
        String html = renderer.toSafeHtml("**bold** and `code` and [docs](https://example.com)");
        assertThat(html).contains("<strong>bold</strong>", "<code>code</code>", "href=\"https://example.com\"",
                "rel=\"noopener noreferrer nofollow\"");
    }

    @Test
    void rendersGfmTables() {
        String html = renderer.toSafeHtml("| Prep | Example |\n|---|---|\n| before | Run the tests **before merging**. |");
        assertThat(html).contains("<table>", "<th>Prep</th>", "<td>before</td>", "<strong>before merging</strong>");
    }

    @Test
    void wrapsCrossMarkForColourEmojiFont() {
        assertThat(renderer.toSafeHtml("❌ **wrong**")).contains("<span class=\"emoji\">❌</span> <strong>wrong</strong>");
        assertThat(renderer.toSafeHtml("<span class=\"emoji\">x</span>")).doesNotContain("<span");
    }
}
