package dev.sensei.lesson;

/**
 * @author ricardogtx
 */
public enum QuestionType {
    MULTIPLE_CHOICE, FILL_BLANK, FREE_TEXT, COMMAND_OUTPUT;

    /** Objective questions are graded by the backend against the answer key, without the model. */
    public boolean isObjective() {
        return this == MULTIPLE_CHOICE || this == FILL_BLANK;
    }
}
