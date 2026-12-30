package dev.sensei.syllabus;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Turns a subtitle file into compact text for the teacher: cue numbers and end times are dropped and a
 * {@code [mm:ss]} mark starts a new paragraph about every minute, so the teacher can point to the moment
 * of the video worth rewatching.
 *
 * @author ricardogtx
 */
public final class Transcript {

    static final long MAX_FILE_BYTES = 3_000_000;
    private static final Pattern TIME = Pattern.compile("^(\\d{1,2}):(\\d{2}):(\\d{2})[,.]\\d{1,3}\\s*-->");

    private Transcript() {
    }

    public static String read(Path file, int maxChars) {
        try {
            if (Files.size(file) > MAX_FILE_BYTES) {
                throw new IllegalStateException("Transcript too large: " + file.getFileName());
            }
            return compact(Files.readString(file, StandardCharsets.UTF_8), maxChars);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static String compact(String srt, int maxChars) {
        StringBuilder out = new StringBuilder();
        int lastMark = -60;
        int current = 0;
        boolean timed = srt.contains("-->");
        for (String raw : srt.replace("\r", "").split("\n")) {
            String line = raw.strip();
            Matcher m = TIME.matcher(line);
            if (m.find()) {
                current = Integer.parseInt(m.group(1)) * 3600 + Integer.parseInt(m.group(2)) * 60
                        + Integer.parseInt(m.group(3));
                continue;
            }
            if (line.isEmpty() || (timed && line.matches("\\d+"))) {
                continue;
            }
            if (timed && current - lastMark >= 60) {
                if (!out.isEmpty()) {
                    out.append("\n\n");
                }
                out.append('[').append(stamp(current)).append("] ");
                lastMark = current;
            } else if (!out.isEmpty()) {
                out.append(' ');
            }
            out.append(line);
            if (out.length() >= maxChars) {
                return out.substring(0, maxChars) + "\n[…transcript truncated]";
            }
        }
        return out.toString();
    }

    static String stamp(int seconds) {
        int h = seconds / 3600;
        int m = seconds % 3600 / 60;
        int s = seconds % 60;
        return h > 0 ? String.format("%d:%02d:%02d", h, m, s) : String.format("%02d:%02d", m, s);
    }
}
