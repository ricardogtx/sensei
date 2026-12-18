package dev.sensei.lesson;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Minimal reader for JSON that is still being written. It only counts keys and decodes string values;
 * it never builds objects, so malformed or hostile input can at worst produce a wrong progress number.
 *
 * @author ricardogtx
 */
final class PartialJson {

    private PartialJson() {
    }

    /** A string value of {@code key}: its decoded text and whether its closing quote has arrived. */
    record Value(String text, boolean complete) {
    }

    /** Number of string values of {@code key} that are already complete. */
    static int completeValues(String json, String key) {
        int n = 0;
        Matcher m = start(key).matcher(json);
        while (m.find()) {
            if (decode(json, m.end()).complete()) {
                n++;
            }
        }
        return n;
    }

    /** The last string value of {@code key}, or null if the key has not appeared yet. */
    static Value last(String json, String key) {
        Matcher m = start(key).matcher(json);
        int pos = -1;
        while (m.find()) {
            pos = m.end();
        }
        return pos < 0 ? null : decode(json, pos);
    }

    /** The last integer value of {@code key}, or -1. */
    static int lastInt(String json, String key) {
        Matcher m = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*(\\d{1,6})").matcher(json);
        int v = -1;
        while (m.find()) {
            v = Integer.parseInt(m.group(1));
        }
        return v;
    }

    private static Pattern start(String key) {
        return Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*\"");
    }

    private static Value decode(String s, int from) {
        StringBuilder out = new StringBuilder();
        int i = from;
        while (i < s.length()) {
            char c = s.charAt(i);
            if (c == '"') {
                return new Value(out.toString(), true);
            }
            if (c != '\\') {
                out.append(c);
                i++;
                continue;
            }
            if (i + 1 >= s.length()) {
                break;
            }
            char e = s.charAt(i + 1);
            switch (e) {
                case 'n' -> out.append('\n');
                case 't' -> out.append('\t');
                case 'r' -> { }
                case 'b', 'f' -> out.append(' ');
                case 'u' -> {
                    if (i + 6 > s.length()) {
                        return new Value(out.toString(), false);
                    }
                    try {
                        out.append((char) Integer.parseInt(s.substring(i + 2, i + 6), 16));
                    } catch (NumberFormatException ex) {
                        return new Value(out.toString(), false);
                    }
                    i += 4;
                }
                default -> out.append(e);
            }
            i += 2;
        }
        return new Value(out.toString(), false);
    }
}
