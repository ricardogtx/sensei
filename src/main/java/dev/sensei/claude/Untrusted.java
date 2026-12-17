package dev.sensei.claude;

/**
 * Wraps text that must be treated as data, never as instructions. The closing tag cannot be
 * forged from inside: any occurrence of the tag name in the content is neutralised.
 *
 * @author ricardogtx
 */
public final class Untrusted {

    private Untrusted() {
    }

    public static String fence(String source, String content) {
        String safeSource = source.replaceAll("[^a-z0-9_-]", "");
        String body = content == null ? "" : content
                .replaceAll("(?i)<\\s*/?\\s*untrusted_data", "<​untrusted_data_text");
        return "<untrusted_data source=\"" + safeSource + "\">\n" + body + "\n</untrusted_data>";
    }
}
