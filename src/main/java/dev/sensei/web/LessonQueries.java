package dev.sensei.web;

import dev.sensei.lesson.Answer;
import dev.sensei.lesson.Lesson;
import dev.sensei.lesson.LessonMessageRepository;
import dev.sensei.lesson.LessonRepository;
import dev.sensei.lesson.LessonStatus;
import dev.sensei.lesson.Question;
import dev.sensei.lesson.QuestionType;
import dev.sensei.lesson.TeacherProgress;
import dev.sensei.lesson.Verdict;
import dev.sensei.render.MarkdownRenderer;
import dev.sensei.syllabus.CoursePlan;
import dev.sensei.web.Views.Attempt;
import dev.sensei.web.Views.LessonPage;
import dev.sensei.web.Views.LessonSummary;
import dev.sensei.web.Views.Message;
import dev.sensei.web.Views.Progress;
import dev.sensei.web.Views.QuestionView;
import dev.sensei.web.Views.Section;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Builds view models. All teacher text goes through {@link MarkdownRenderer} (escape + sanitize).
 * Answer keys are only included once the learner has answered.
 *
 * @author ricardogtx
 */
@Service
public class LessonQueries {

    private final LessonRepository lessons;
    private final LessonMessageRepository messages;
    private final MarkdownRenderer markdown;
    private final JsonMapper json;

    public LessonQueries(LessonRepository lessons, LessonMessageRepository messages, MarkdownRenderer markdown,
                         JsonMapper json, dev.sensei.syllabus.CoursePlan plans) {
        this.plans = plans;
        this.lessons = lessons;
        this.messages = messages;
        this.markdown = markdown;
        this.json = json;
    }

    @Transactional(readOnly = true)
    public List<LessonSummary> summaries(Long courseId) {
        return lessons.findByCourseIdOrderByNumberDesc(courseId).stream()
                .map(l -> new LessonSummary(l.getId(), l.getNumber(), l.getTitle(), l.getStatus(), l.getCreatedAt(),
                        Dashboard.firstAttemptScore(l)))
                .toList();
    }

    private final dev.sensei.syllabus.CoursePlan plans;

    @Transactional(readOnly = true)
    public LessonStatus status(Long lessonId) {
        return lessons.findById(lessonId).orElseThrow().getStatus();
    }

    @Transactional(readOnly = true)
    public LessonPage page(Long lessonId) {
        Lesson l = lessons.findById(lessonId).orElseThrow();
        boolean answered = l.getStatus() == LessonStatus.CORRECTING || l.getStatus() == LessonStatus.CORRECTED
                || l.getStatus() == LessonStatus.CLOSED
                || (l.getStatus() == LessonStatus.FAILED && l.getQuestions().stream().anyMatch(q -> !q.getAnswers().isEmpty()));
        Map<String, List<QuestionView>> bySection = new LinkedHashMap<>();
        for (Question q : l.getQuestions()) {
            bySection.computeIfAbsent(Objects.requireNonNullElse(q.getSection(), ""), k -> new ArrayList<>())
                    .add(view(q, answered));
        }
        List<Section> sections = bySection.entrySet().stream().map(e -> new Section(e.getKey(), e.getValue())).toList();
        List<Message> msgs = messages.findByLessonIdOrderByCreatedAtAsc(lessonId).stream()
                .map(m -> new Message(m.getRole(), markdown.toSafeHtml(teacherMarks(m.getContentMarkdown())), m.getCreatedAt()))
                .toList();
        return new LessonPage(l.getId(), l.getCourse().getSlug(), l.getCourse().getName(), l.getNumber(), l.getTitle(),
                l.getTopic(), l.getStatus(), markdown.toSafeHtml(l.getIntroMarkdown()),
                markdown.toSafeHtml(teacherMarks(l.getSummaryMarkdown())), sections, msgs, answered,
                plans.label(l.getCourse(), l.getSourceKeys()));
    }

    private QuestionView view(Question q, boolean answered) {
        List<String> options = q.getOptionsJson() == null ? List.of()
                : json.readValue(q.getOptionsJson(), new TypeReference<List<String>>() { });
        Answer a = q.latestAnswer();
        String response = a == null ? "" : a.getResponseText();
        String responseLabel = response;
        String keyLabel = null;
        if (q.getType() == QuestionType.MULTIPLE_CHOICE) {
            responseLabel = optionLabel(options, response);
            if (answered) {
                keyLabel = optionLabel(options, q.getAnswerKey());
            }
        } else if (answered && q.getAnswerKey() != null && !q.getAnswerKey().isBlank()) {
            keyLabel = q.getAnswerKey().replace("|", " / ");
        }
        List<Attempt> previous = new ArrayList<>();
        for (Answer p : q.getAnswers()) {
            if (p != a) {
                String label = q.getType() == QuestionType.MULTIPLE_CHOICE ? optionLabel(options, p.getResponseText())
                        : p.getResponseText();
                previous.add(new Attempt(p.getAttempt(), label, p.getVerdict(),
                        markdown.toSafeHtml(teacherMarks(p.getFeedbackMarkdown()))));
            }
        }
        boolean canRewrite = q.getLesson().getStatus() == LessonStatus.CORRECTED && a != null
                && a.getVerdict() != null && a.getVerdict() != Verdict.CORRECT
                && CoursePlan.rewriteAllowed(q.getAnswers().size(), plans.maxRewrites(q.getLesson().getCourse()));
        return new QuestionView(q.getId(), q.getPosition(), q.getType(), markdown.toSafeHtml(q.getPromptMarkdown()),
                options, response, responseLabel, a == null ? null : a.getVerdict(),
                a == null ? "" : markdown.toSafeHtml(teacherMarks(a.getFeedbackMarkdown())), keyLabel, q.getAnswers().size(),
                previous, canRewrite);
    }

    /** Live progress of the teacher, with the text being written passed through the sanitizer. */
    public Optional<Progress> progress(Long lessonId, TeacherProgress live) {
        return live.view(lessonId).map(v -> new Progress(v.task(), v.writing(), v.done(), v.total(), v.percent(),
                v.currentPosition(), v.previewMarkdown() == null ? null
                        : markdown.toSafeHtml(teacherMarks(PromptPreview.tail(v.previewMarkdown(), 3000)))));
    }

    private static String optionLabel(List<String> options, String index) {
        try {
            int i = Integer.parseInt(index == null ? "" : index.trim());
            return i >= 0 && i < options.size() ? (char) ('a' + i) + ") " + options.get(i) : index;
        } catch (NumberFormatException e) {
            return index;
        }
    }

    private static final java.util.regex.Pattern CROSS = java.util.regex.Pattern.compile("^(\\s*(?:>\\s*)?(?:[-*+]\\s+|\\d+\\.\\s+)?)[×✗✘](?=\\s)", java.util.regex.Pattern.MULTILINE);

    /** A cross between two terms is a comparison ("want to × be used to"): show it as "vs." so it is never read as an error mark. */
    private static final java.util.regex.Pattern VERSUS = java.util.regex.Pattern.compile("[ \\t]+[×✗✘][ \\t]+(?=\\D)");

    /** Shows error marks as ❌ even in feedback written before the formatting rule existed. */
    static String teacherMarks(String md) {
        return md == null ? null : VERSUS.matcher(CROSS.matcher(md).replaceAll("$1❌")).replaceAll(" vs. ");
    }
}
