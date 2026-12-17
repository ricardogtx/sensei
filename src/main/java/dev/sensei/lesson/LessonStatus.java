package dev.sensei.lesson;

/**
 * @author ricardogtx
 */
public enum LessonStatus {
    /** Teacher is generating the lesson. */
    GENERATING,
    /** Learner is answering. */
    OPEN,
    /** Answers sent, teacher is correcting. */
    CORRECTING,
    /** Correction done; rewrites and questions may still happen. */
    CORRECTED,
    /** Finished and recorded in the progress. */
    CLOSED,
    /** Generation or correction failed; can be retried. */
    FAILED
}
