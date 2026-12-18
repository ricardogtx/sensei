package dev.sensei.lesson;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

/**
 * Typed views of the teacher's structured output. Claude Code validates the JSON against the
 * schema; these records are parsed strictly (unknown fields fail) as a second check.
 *
 * @author ricardogtx
 */
public final class TeacherOutputs {

    private TeacherOutputs() {
    }

    public record LessonPlan(
            String title,
            String topic,
            @JsonProperty("intro_markdown") String introMarkdown,
            List<PlannedQuestion> questions) {
    }

    public record PlannedQuestion(
            String section,
            QuestionType type,
            @JsonProperty("prompt_markdown") String promptMarkdown,
            List<String> options,
            @JsonProperty("answer_key") String answerKey) {
    }

    public record Correction(
            List<CorrectionItem> items,
            @JsonProperty("summary_markdown") String summaryMarkdown,
            ProgressUpdate progress) {
    }

    public record RewriteCorrection(List<CorrectionItem> items) {
    }

    public record CorrectionItem(int position, Verdict verdict, @JsonProperty("feedback_markdown") String feedbackMarkdown) {
    }

    public record ProgressUpdate(
            @JsonProperty("weak_points") List<WeakPointUpdate> weakPoints,
            List<VocabularyUpdate> vocabulary,
            @JsonProperty("target_errors") List<TargetErrorUpdate> targetErrors) {
    }

    public record WeakPointUpdate(String title, @JsonProperty("detail_markdown") String detailMarkdown, int priority,
                                  @JsonProperty("free_production") String freeProduction) {
    }

    public record VocabularyUpdate(String term, String meaning, String result) {
    }

    public record TargetErrorUpdate(@JsonProperty("wrong_form") String wrongForm,
                                    @JsonProperty("right_form") String rightForm,
                                    String rule, boolean priority) {
    }

    public record Reply(@JsonProperty("reply_markdown") String replyMarkdown,
                        @JsonProperty("dictionary_lookups") List<String> dictionaryLookups) {
    }
}
