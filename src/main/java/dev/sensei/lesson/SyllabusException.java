package dev.sensei.lesson;

/**
 * A syllabus course cannot start a new lesson: every class is done, or the next one has no transcript yet.
 *
 * @author ricardogtx
 */
public class SyllabusException extends RuntimeException {

    public enum Reason { FINISHED, NOT_READY }

    private final Reason reason;

    public SyllabusException(Reason reason) {
        super("Syllabus: " + reason);
        this.reason = reason;
    }

    public Reason reason() {
        return reason;
    }
}
