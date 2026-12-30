package dev.sensei.web;

import dev.sensei.lesson.LessonStatus;
import dev.sensei.lesson.MessageRole;
import dev.sensei.lesson.QuestionType;
import dev.sensei.lesson.Verdict;
import java.time.Instant;
import java.util.List;

/**
 * Read-only view models (built inside a transaction, rendered outside it).
 *
 * @author ricardogtx
 */
public final class Views {

    private Views() {
    }

    public record LessonSummary(Long id, int number, String title, LessonStatus status, Instant createdAt, Integer score) {
    }

    public record LessonPage(Long id, String courseSlug, String courseName, int number, String title, String topic,
                             LessonStatus status, String introHtml, String summaryHtml,
                             List<Section> sections, List<Message> messages, boolean answersVisible,
                             String source) {

        public boolean canRewrite() {
            return status == LessonStatus.CORRECTED
                    && sections.stream().flatMap(s -> s.questions().stream()).anyMatch(QuestionView::canRewrite);
        }

        public int questionCount() {
            return sections.stream().mapToInt(s -> s.questions().size()).sum();
        }
        public boolean busy() {
            return status == LessonStatus.GENERATING || status == LessonStatus.CORRECTING;
        }
    }

    public record Section(String title, List<QuestionView> questions) {
    }

    public record QuestionView(Long id, int position, QuestionType type, String promptHtml, List<String> options,
                               String response, String responseLabel, Verdict verdict, String feedbackHtml,
                               String answerKeyLabel, int attempts, List<Attempt> previousAttempts,
                               boolean canRewrite) {

        private static final java.util.regex.Pattern GAP = java.util.regex.Pattern.compile("_{3,}(?![^<]*>)");

        /** True when a fill-in prompt has a visible gap where the input field can be placed inline. */
        public boolean hasInlineGap() {
            return type == QuestionType.FILL_BLANK && GAP.matcher(promptHtml).find();
        }

        /** Sanitized prompt HTML before the first gap (only meaningful when {@link #hasInlineGap()}). */
        public String promptBeforeGap() {
            java.util.regex.Matcher m = GAP.matcher(promptHtml);
            return m.find() ? promptHtml.substring(0, m.start()) : promptHtml;
        }

        /** Sanitized prompt HTML after the first gap. */
        public String promptAfterGap() {
            java.util.regex.Matcher m = GAP.matcher(promptHtml);
            return m.find() ? promptHtml.substring(m.end()) : "";
        }
    }

    /** An earlier attempt of a question (shown collapsed above the latest one). */
    public record Attempt(int number, String responseLabel, Verdict verdict, String feedbackHtml) {
    }

    /** Live teacher progress for the status fragment; previewHtml is already sanitized. */
    public record Progress(dev.sensei.lesson.TeacherProgress.Task task, boolean writing, int done, int total,
                           int percent, int currentPosition, String previewHtml) {
    }

    public record Message(MessageRole role, String html, Instant createdAt) {
    }
}
