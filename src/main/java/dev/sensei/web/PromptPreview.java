package dev.sensei.web;

/**
 * Helpers for showing text that is still being written.
 *
 * @author ricardogtx
 */
final class PromptPreview {

    private PromptPreview() {
    }

    /** Keeps the end of a long text (the part being written), cutting at a line break when possible. */
    static String tail(String s, int max) {
        if (s.length() <= max) {
            return s;
        }
        String t = s.substring(s.length() - max);
        int nl = t.indexOf('\n');
        return "…" + (nl >= 0 && nl < 400 ? t.substring(nl) : t);
    }
}
