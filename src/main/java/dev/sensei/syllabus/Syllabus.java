package dev.sensei.syllabus;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Ordered index of the recorded classes of a course, read from a private TSV file:
 * <pre>key &lt;TAB&gt; group &lt;TAB&gt; title &lt;TAB&gt; minutes &lt;TAB&gt; transcript</pre>
 * Lines starting with {@code #} are comments. {@code transcript} is a path relative to the TSV file's
 * directory (an {@code .srt} or plain text file); it may not exist yet (the class is "not ready").
 * Paths that escape that directory are rejected, so a tampered index cannot make the platform read
 * other files.
 *
 * @author ricardogtx
 */
public record Syllabus(List<Unit> units) {

    static final long MAX_INDEX_BYTES = 2_000_000;
    static final int MAX_UNITS = 5_000;

    public record Unit(String key, String group, String title, int minutes, Path transcript) {

        public boolean ready() {
            return Files.isRegularFile(transcript);
        }

        public String label() {
            return group + " · " + title + " (" + minutes + " min)";
        }
    }

    public static Syllabus load(Path file) {
        try {
            Path real = file.toRealPath();
            if (!Files.isRegularFile(real) || Files.size(real) > MAX_INDEX_BYTES) {
                throw new IllegalStateException("Syllabus index missing or too large: " + file.getFileName());
            }
            return parse(Files.readAllLines(real, StandardCharsets.UTF_8), real.getParent());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static Syllabus parse(List<String> lines, Path base) {
        Path root = base.toAbsolutePath().normalize();
        List<Unit> units = new ArrayList<>();
        Set<String> keys = new HashSet<>();
        int n = 0;
        for (String line : lines) {
            n++;
            if (line.isBlank() || line.startsWith("#")) {
                continue;
            }
            String[] f = line.split("\t", -1);
            if (f.length != 5) {
                throw new IllegalStateException("Syllabus line " + n + ": expected 5 tab-separated fields");
            }
            String key = f[0].strip();
            if (!key.matches("[A-Za-z0-9._/-]{1,120}") || !keys.add(key)) {
                throw new IllegalStateException("Syllabus line " + n + ": invalid or repeated key");
            }
            int minutes;
            try {
                minutes = Integer.parseInt(f[3].strip());
            } catch (NumberFormatException e) {
                throw new IllegalStateException("Syllabus line " + n + ": minutes is not a number");
            }
            Path rel = Path.of(f[4].strip());
            Path transcript = root.resolve(rel).normalize();
            if (rel.isAbsolute() || !transcript.startsWith(root)) {
                throw new IllegalStateException("Syllabus line " + n + ": transcript outside the syllabus directory");
            }
            units.add(new Unit(key, clip(f[1]), clip(f[2]), Math.max(0, minutes), transcript));
            if (units.size() > MAX_UNITS) {
                throw new IllegalStateException("Syllabus has too many entries");
            }
        }
        return new Syllabus(List.copyOf(units));
    }

    /**
     * The classes for the next lesson: the first class not used yet, plus the following ones of the same
     * group while the lesson is shorter than {@code minMinutes} (and they are ready).
     */
    public List<Unit> next(Set<String> used, int minMinutes) {
        List<Unit> picked = new ArrayList<>();
        int total = 0;
        for (Unit u : units) {
            if (used.contains(u.key())) {
                if (!picked.isEmpty()) {
                    break;
                }
                continue;
            }
            if (!picked.isEmpty() && (!u.group().equals(picked.get(0).group()) || total >= minMinutes || !u.ready())) {
                break;
            }
            picked.add(u);
            total += u.minutes();
            if (!u.ready()) {
                break;
            }
        }
        return picked;
    }

    public Unit byKey(String key) {
        return units.stream().filter(u -> u.key().equals(key)).findFirst().orElse(null);
    }

    private static String clip(String s) {
        String t = s.strip();
        return t.length() > 200 ? t.substring(0, 200) : t;
    }
}
