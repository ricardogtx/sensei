package dev.sensei.lesson;

import dev.sensei.claude.TeacherListener;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * What the teacher is doing right now, per lesson. Kept in memory only: it is a live view, not history.
 *
 * @author ricardogtx
 */
@Component
public class TeacherProgress {

    public enum Task { GENERATING, CORRECTING, REWRITES, REPLYING }

    /** Raw state; {@code partialJson} is untrusted and must go through {@link #view} before display. */
    public record Snapshot(Task task, boolean writing, String partialJson, int total) {
    }

    /** Display-ready progress: counts plus the text currently being written (Markdown, untrusted). */
    public record View(Task task, boolean writing, int done, int total, int currentPosition, String previewMarkdown) {

        public int percent() {
            return total <= 0 ? 0 : Math.min(100, done * 100 / total);
        }
    }

    private final Map<Long, Snapshot> live = new ConcurrentHashMap<>();

    public TeacherListener track(Long lessonId, Task task, int total) {
        live.put(lessonId, new Snapshot(task, false, "", total));
        return new TeacherListener() {
            @Override
            public void onThinking() {
                live.computeIfPresent(lessonId, (k, s) -> new Snapshot(s.task(), false, s.partialJson(), s.total()));
            }

            @Override
            public void onOutput(String partialJson) {
                live.computeIfPresent(lessonId, (k, s) -> new Snapshot(s.task(), true, partialJson, s.total()));
            }
        };
    }

    public void clear(Long lessonId) {
        live.remove(lessonId);
    }

    public Optional<View> view(Long lessonId) {
        Snapshot s = live.get(lessonId);
        return s == null ? Optional.empty() : Optional.of(view(s));
    }

    static View view(Snapshot s) {
        String json = s.partialJson();
        return switch (s.task()) {
            case GENERATING -> new View(s.task(), s.writing(), PartialJson.completeValues(json, "prompt_markdown"),
                    s.total(), -1, null);
            case CORRECTING, REWRITES -> {
                PartialJson.Value current = PartialJson.last(json, "feedback_markdown");
                String preview = current == null || current.complete() ? null : current.text();
                yield new View(s.task(), s.writing(), PartialJson.completeValues(json, "feedback_markdown"), s.total(),
                        PartialJson.lastInt(json, "position"), preview);
            }
            case REPLYING -> {
                PartialJson.Value reply = PartialJson.last(json, "reply_markdown");
                yield new View(s.task(), s.writing(), 0, 0, -1, reply == null ? null : reply.text());
            }
        };
    }
}
