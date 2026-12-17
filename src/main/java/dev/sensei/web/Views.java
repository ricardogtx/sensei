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

    public record LessonSummary(Long id, int number, String title, LessonStatus status, Instant createdAt) {
    }

    public record LessonPage(Long id, String courseSlug, String courseName, int number, String title, String topic,
                             LessonStatus status, String introHtml, String summaryHtml,
                             List<Section> sections, List<Message> messages, boolean answersVisible) {
        public boolean busy() {
            return status == LessonStatus.GENERATING || status == LessonStatus.CORRECTING;
        }
    }

    public record Section(String title, List<QuestionView> questions) {
    }

    public record QuestionView(Long id, int position, QuestionType type, String promptHtml, List<String> options,
                               String response, String responseLabel, Verdict verdict, String feedbackHtml,
                               String answerKeyLabel, int attempts) {
    }

    public record Message(MessageRole role, String html, Instant createdAt) {
    }
}
