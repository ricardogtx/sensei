package dev.sensei.lesson;

import static org.assertj.core.api.Assertions.assertThat;

import dev.sensei.lesson.TeacherProgress.Snapshot;
import dev.sensei.lesson.TeacherProgress.Task;
import org.junit.jupiter.api.Test;

/**
 * @author ricardogtx
 */
class PartialJsonTest {

    private static final String CUT = "{\"items\": [{\"position\": 1, \"verdict\": \"CORRECT\", \"feedback_markdown\": \"Good \\\"job\\\"\\n✅\"},"
            + " {\"position\": 2, \"verdict\": \"WRONG\", \"feedback_markdown\": \"❌ **have written** → wri";

    @Test
    void countsOnlyCompleteValues() {
        assertThat(PartialJson.completeValues(CUT, "feedback_markdown")).isEqualTo(1);
        assertThat(PartialJson.lastInt(CUT, "position")).isEqualTo(2);
    }

    @Test
    void decodesTheValueBeingWritten() {
        PartialJson.Value v = PartialJson.last(CUT, "feedback_markdown");
        assertThat(v.complete()).isFalse();
        assertThat(v.text()).isEqualTo("❌ **have written** → wri");
        assertThat(PartialJson.last("{\"a\": \"x\\\"y\"}", "a")).isEqualTo(new PartialJson.Value("x\"y", true));
    }

    @Test
    void stopsSafelyInsideAnEscape() {
        assertThat(PartialJson.last("{\"a\": \"abc\\", "a").text()).isEqualTo("abc");
        assertThat(PartialJson.last("{\"a\": \"abc\\u00", "a").text()).isEqualTo("abc");
        assertThat(PartialJson.last("{\"b\": 1}", "a")).isNull();
    }

    @Test
    void keyTextInsideAStringValueIsNotCounted() {
        String json = "{\"reply_markdown\": \"write \\\"feedback_markdown\\\": \\\"x\\\" like this\"}";
        assertThat(PartialJson.completeValues(json, "feedback_markdown")).isZero();
    }

    @Test
    void progressViewForACorrection() {
        TeacherProgress.View v = TeacherProgress.view(new Snapshot(Task.CORRECTING, true, CUT, 16));
        assertThat(v.done()).isEqualTo(1);
        assertThat(v.currentPosition()).isEqualTo(2);
        assertThat(v.percent()).isEqualTo(6);
        assertThat(v.previewMarkdown()).startsWith("❌");
    }
}
