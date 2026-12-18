package dev.sensei.claude;

/**
 * Receives live updates while the teacher is working, so the page can show progress instead of a spinner.
 * The partial JSON is untrusted model output: callers must only count keys in it or render it through
 * the Markdown sanitizer, exactly like the final answer.
 *
 * @author ricardogtx
 */
public interface TeacherListener {

    TeacherListener NONE = new TeacherListener() {
    };

    /** The model started reasoning before writing its answer. */
    default void onThinking() {
    }

    /** The structured answer being written so far (accumulated, possibly cut in the middle of a value). */
    default void onOutput(String partialJson) {
    }
}
