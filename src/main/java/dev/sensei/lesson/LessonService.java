package dev.sensei.lesson;

import dev.sensei.claude.ClaudeRunner;
import dev.sensei.claude.TeacherException;
import dev.sensei.claude.TeacherTemplates;
import dev.sensei.claude.TeacherTurn;
import dev.sensei.course.Course;
import dev.sensei.course.CourseRepository;
import dev.sensei.learning.Activity;
import dev.sensei.learning.ProgressService;
import dev.sensei.learning.StudyStreak;
import dev.sensei.lesson.TeacherProgress.Task;
import dev.sensei.lesson.TeacherOutputs.Correction;
import dev.sensei.lesson.TeacherOutputs.CorrectionItem;
import dev.sensei.lesson.TeacherOutputs.LessonPlan;
import dev.sensei.lesson.TeacherOutputs.PlannedQuestion;
import dev.sensei.lesson.TeacherOutputs.Reply;
import dev.sensei.lesson.TeacherOutputs.RewriteCorrection;
import dev.sensei.sync.ProgressExporter;
import dev.sensei.syllabus.CoursePlan;
import dev.sensei.syllabus.Syllabus;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Lesson lifecycle: generate → answer → correct → talk (questions / rewrites) → close.
 * Teacher calls run in the background; the UI polls the lesson status. Database work happens in
 * short transactions, never while waiting for the model.
 *
 * @author ricardogtx
 */
@Service
public class LessonService {

    private static final Logger log = LoggerFactory.getLogger(LessonService.class);
    static final int MAX_ANSWER_LENGTH = 4000;
    static final int MAX_MESSAGE_LENGTH = 6000;

    private final CourseRepository courses;
    private final LessonRepository lessons;
    private final LessonMessageRepository messages;
    private final PromptBuilder prompts;
    private final TeacherTemplates templates;
    private final ClaudeRunner claude;
    private final ProgressService progress;
    private final ProgressExporter exporter;
    private final TeacherProgress live;
    private final StudyStreak streak;
    private final CoursePlan plans;
    private final TransactionTemplate tx;
    private final JsonMapper strictJson;
    private final Clock clock;
    private final ExecutorService worker = Executors.newSingleThreadExecutor(Thread.ofVirtual().factory());

    public LessonService(CourseRepository courses, LessonRepository lessons, LessonMessageRepository messages,
                         PromptBuilder prompts, TeacherTemplates templates, ClaudeRunner claude, ProgressService progress,
                         ProgressExporter exporter, TeacherProgress live, StudyStreak streak, CoursePlan plans,
                         TransactionTemplate tx,
                         JsonMapper json, Clock clock) {
        this.courses = courses;
        this.lessons = lessons;
        this.messages = messages;
        this.prompts = prompts;
        this.templates = templates;
        this.claude = claude;
        this.progress = progress;
        this.exporter = exporter;
        this.live = live;
        this.streak = streak;
        this.plans = plans;
        this.tx = tx;
        this.strictJson = json.rebuild().enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES).build();
        this.clock = clock;
    }

    // ---------------------------------------------------------------- generate

    public Long startLesson(String courseSlug) {
        record Created(Long id, String prompt) {
        }
        Created created = tx.execute(s -> {
            Course course = courses.findBySlug(courseSlug).orElseThrow();
            List<Syllabus.Unit> units = List.of();
            if (plans.syllabus(course).isPresent()) {
                units = plans.nextUnits(course);
                if (units.isEmpty()) {
                    throw new SyllabusException(SyllabusException.Reason.FINISHED);
                }
                if (!units.stream().allMatch(Syllabus.Unit::ready)) {
                    throw new SyllabusException(SyllabusException.Reason.NOT_READY);
                }
            }
            int number = lessons.maxNumber(course.getId()) + 1;
            Lesson lesson = lessons.save(new Lesson(course, number, "Lesson " + number));
            lesson.setClaudeSessionId(ClaudeRunner.newSessionId());
            lesson.setSourceKeys(units.stream().map(Syllabus.Unit::key).toList());
            String prompt = units.isEmpty() ? prompts.newLesson(course, number, today())
                    : prompts.newSourceLesson(course, number, today(), units);
            return new Created(lesson.getId(), prompt);
        });
        worker.submit(() -> generate(created.id(), created.prompt()));
        return created.id();
    }

    void generate(Long lessonId, String prompt) {
        String session = tx.execute(s -> lessons.findById(lessonId).orElseThrow().getClaudeSessionId());
        try {
            JsonNode out = claude.teacher(new TeacherTurn(lessonId, session, false, prompt, templates.schema("lesson")),
                    live.track(lessonId, Task.GENERATING, 0)).output();
            LessonPlan plan = strictJson.treeToValue(out, LessonPlan.class);
            validate(plan);
            tx.executeWithoutResult(s -> {
                Lesson lesson = lessons.findById(lessonId).orElseThrow();
                lesson.fillContent(plan.title(), plan.topic(), plan.introMarkdown());
                int pos = 1;
                for (PlannedQuestion q : plan.questions()) {
                    lesson.addQuestion(new Question(pos++, q.section(), q.type(), q.promptMarkdown(),
                            optionsJson(q), q.answerKey()));
                }
                lesson.changeStatus(LessonStatus.OPEN);
            });
        } catch (RuntimeException e) {
            fail(lessonId, "generation", e);
        } finally {
            live.clear(lessonId);
        }
    }

    static void validate(LessonPlan plan) {
        for (PlannedQuestion q : plan.questions()) {
            if (q.type() == QuestionType.MULTIPLE_CHOICE) {
                if (q.options() == null || q.options().size() < 2) {
                    throw new TeacherException("Multiple-choice question without options");
                }
                int idx;
                try {
                    idx = Integer.parseInt(q.answerKey() == null ? "" : q.answerKey().trim());
                } catch (NumberFormatException e) {
                    throw new TeacherException("Multiple-choice answer key is not an option index");
                }
                if (idx < 0 || idx >= q.options().size()) {
                    throw new TeacherException("Multiple-choice answer key out of range");
                }
            }
        }
    }

    private String optionsJson(PlannedQuestion q) {
        return q.type() == QuestionType.MULTIPLE_CHOICE ? strictJson.writeValueAsString(q.options()) : null;
    }

    // ---------------------------------------------------------------- answer + correct

    /** Stores the answers, grades objective questions locally and asks the teacher for the rest. */
    public void submitAnswers(Long lessonId, Map<Long, String> responses) {
        String prompt = tx.execute(s -> {
            Lesson lesson = lessons.findById(lessonId).orElseThrow();
            if (lesson.getStatus() != LessonStatus.OPEN) {
                throw new IllegalStateException("Lesson is not open for answers");
            }
            Map<Question, Answer> latest = new LinkedHashMap<>();
            for (Question q : lesson.getQuestions()) {
                String text = clip(responses.getOrDefault(q.getId(), ""), MAX_ANSWER_LENGTH);
                Answer a = q.addAnswer(text);
                if (q.getType().isObjective()) {
                    a.grade(ObjectiveGrader.grade(q.getType(), q.getAnswerKey(), text), null);
                }
                latest.put(q, a);
            }
            lesson.changeStatus(LessonStatus.CORRECTING);
            streak.record(lesson.getCourse(), Activity.Kind.LESSON);
            return prompts.correction(lesson, latest, today());
        });
        worker.submit(() -> correct(lessonId, prompt));
    }

    void correct(Long lessonId, String prompt) {
        record Ctx(String session, int total) {
        }
        Ctx ctx = tx.execute(s -> {
            Lesson l = lessons.findById(lessonId).orElseThrow();
            return new Ctx(l.getClaudeSessionId(), l.getQuestions().size());
        });
        try {
            JsonNode out = claude.teacher(new TeacherTurn(lessonId, ctx.session(), true, prompt, templates.schema("correction")),
                    live.track(lessonId, Task.CORRECTING, ctx.total())).output();
            Correction c = strictJson.treeToValue(out, Correction.class);
            tx.executeWithoutResult(s -> {
                Lesson lesson = lessons.findById(lessonId).orElseThrow();
                Map<Integer, CorrectionItem> byPos = new LinkedHashMap<>();
                for (CorrectionItem i : c.items()) {
                    byPos.put(i.position(), i);
                }
                for (Question q : lesson.getQuestions()) {
                    Answer a = q.latestAnswer();
                    CorrectionItem item = byPos.get(q.getPosition());
                    if (a == null || item == null) {
                        continue;
                    }
                    // Objective verdicts come from the local grader, never from the model.
                    Verdict v = q.getType().isObjective() && a.getVerdict() != null ? a.getVerdict() : item.verdict();
                    a.grade(v, item.feedbackMarkdown());
                }
                lesson.setSummaryMarkdown(c.summaryMarkdown());
                progress.apply(lesson.getCourse(), c.progress(), today(), plans.maxReviews(lesson.getCourse()));
                lesson.changeStatus(LessonStatus.CORRECTED);
            });
            exporter.exportQuietly(lessonId);
        } catch (RuntimeException e) {
            fail(lessonId, "correction", e);
        } finally {
            live.clear(lessonId);
        }
    }

    // ---------------------------------------------------------------- rewrites

    /** New attempts for questions that were not right; the teacher corrects only those, in a short session. */
    public void submitRewrites(Long lessonId, Map<Long, String> responses) {
        record Job(String prompt, int total) {
        }
        Job job = tx.execute(s -> {
            Lesson lesson = lessons.findById(lessonId).orElseThrow();
            if (lesson.getStatus() != LessonStatus.CORRECTED) {
                throw new IllegalStateException("Rewrites are only possible after the correction");
            }
            List<Question> rewritten = new ArrayList<>();
            int maxRewrites = plans.maxRewrites(lesson.getCourse());
            for (Question q : lesson.getQuestions()) {
                String text = clip(responses.getOrDefault(q.getId(), ""), MAX_ANSWER_LENGTH);
                Answer last = q.latestAnswer();
                if (text.isBlank() || last == null || last.getVerdict() == Verdict.CORRECT
                        || !CoursePlan.rewriteAllowed(q.getAnswers().size(), maxRewrites)) {
                    continue;
                }
                Answer a = q.addAnswer(text);
                if (q.getType().isObjective()) {
                    a.grade(ObjectiveGrader.grade(q.getType(), q.getAnswerKey(), text), null);
                }
                rewritten.add(q);
            }
            if (rewritten.isEmpty()) {
                return null;
            }
            lesson.changeStatus(LessonStatus.CORRECTING);
            streak.record(lesson.getCourse(), Activity.Kind.REWRITE);
            return new Job(prompts.rewrites(lesson, rewritten, maxRewrites), rewritten.size());
        });
        if (job != null) {
            worker.submit(() -> correctRewrites(lessonId, job.prompt(), job.total()));
        }
    }

    void correctRewrites(Long lessonId, String prompt, int total) {
        try {
            JsonNode out = claude.teacher(new TeacherTurn(lessonId, ClaudeRunner.newSessionId(), false, prompt,
                    templates.schema("rewrites")), live.track(lessonId, Task.REWRITES, total)).output();
            RewriteCorrection c = strictJson.treeToValue(out, RewriteCorrection.class);
            tx.executeWithoutResult(s -> {
                Lesson lesson = lessons.findById(lessonId).orElseThrow();
                Map<Integer, CorrectionItem> byPos = new LinkedHashMap<>();
                for (CorrectionItem i : c.items()) {
                    byPos.put(i.position(), i);
                }
                for (Question q : lesson.getQuestions()) {
                    Answer a = q.latestAnswer();
                    CorrectionItem item = byPos.get(q.getPosition());
                    if (a == null || item == null || a.getCorrectedAt() != null && a.getFeedbackMarkdown() != null) {
                        continue;
                    }
                    Verdict v = q.getType().isObjective() && a.getVerdict() != null ? a.getVerdict() : item.verdict();
                    a.grade(v, item.feedbackMarkdown());
                }
                lesson.changeStatus(LessonStatus.CORRECTED);
            });
            exporter.exportQuietly(lessonId);
        } catch (RuntimeException e) {
            log.warn("Rewrite correction failed for lesson {}: {}", lessonId, e.getMessage());
            tx.executeWithoutResult(s -> {
                Lesson lesson = lessons.findById(lessonId).orElseThrow();
                messages.save(new LessonMessage(lesson, MessageRole.SYSTEM, "⚠️ " + safeMessage(e)));
                lesson.changeStatus(LessonStatus.CORRECTED);
            });
        } finally {
            live.clear(lessonId);
        }
    }

    // ---------------------------------------------------------------- conversation

    public void sendMessage(Long lessonId, String text) {
        String clipped = clip(text, MAX_MESSAGE_LENGTH);
        if (clipped.isBlank()) {
            return;
        }
        String prompt = tx.execute(s -> {
            Lesson lesson = lessons.findById(lessonId).orElseThrow();
            if (lesson.getStatus() != LessonStatus.CORRECTED && lesson.getStatus() != LessonStatus.OPEN) {
                throw new IllegalStateException("The teacher is busy with this lesson");
            }
            List<LessonMessage> history = messages.findByLessonIdOrderByCreatedAtAsc(lessonId);
            messages.save(new LessonMessage(lesson, MessageRole.LEARNER, clipped));
            streak.record(lesson.getCourse(), Activity.Kind.MESSAGE);
            return prompts.reply(lesson, history, clipped);
        });
        LessonStatus previous = tx.execute(s -> {
            Lesson l = lessons.findById(lessonId).orElseThrow();
            LessonStatus st = l.getStatus();
            l.changeStatus(LessonStatus.CORRECTING);
            return st;
        });
        worker.submit(() -> reply(lessonId, prompt, previous));
    }

    void reply(Long lessonId, String prompt, LessonStatus previous) {
        // Fresh short session per message (cheaper than resuming the whole lesson session).
        String session = ClaudeRunner.newSessionId();
        try {
            JsonNode out = claude.teacher(new TeacherTurn(lessonId, session, false, prompt, templates.schema("reply")),
                    live.track(lessonId, Task.REPLYING, 0)).output();
            Reply r = strictJson.treeToValue(out, Reply.class);
            if (r.dictionaryLookups() != null && !r.dictionaryLookups().isEmpty()) {
                List<String> results = new ArrayList<>();
                for (String term : r.dictionaryLookups().stream().limit(3).toList()) {
                    try {
                        results.add(claude.lookup(lessonId, prompts.lookup(term), templates.schema("lookup")).toString());
                    } catch (TeacherException e) {
                        results.add("{\"term\":" + strictJson.writeValueAsString(term) + ",\"found\":false}");
                    }
                }
                JsonNode second = claude.teacher(new TeacherTurn(lessonId, session, true,
                        prompts.lookupResults(results), templates.schema("reply")),
                        live.track(lessonId, Task.REPLYING, 0)).output();
                r = strictJson.treeToValue(second, Reply.class);
            }
            String replyText = r.replyMarkdown();
            tx.executeWithoutResult(s -> {
                Lesson lesson = lessons.findById(lessonId).orElseThrow();
                messages.save(new LessonMessage(lesson, MessageRole.TEACHER, replyText));
                lesson.changeStatus(previous);
            });
        } catch (RuntimeException e) {
            log.warn("Teacher reply failed for lesson {}: {}", lessonId, e.getMessage());
            tx.executeWithoutResult(s -> {
                Lesson lesson = lessons.findById(lessonId).orElseThrow();
                messages.save(new LessonMessage(lesson, MessageRole.SYSTEM, "⚠️ " + safeMessage(e)));
                lesson.changeStatus(previous);
            });
        } finally {
            live.clear(lessonId);
        }
    }

    // ---------------------------------------------------------------- close / retry

    public void close(Long lessonId) {
        tx.executeWithoutResult(s -> {
            Lesson lesson = lessons.findById(lessonId).orElseThrow();
            if (lesson.getStatus() == LessonStatus.CORRECTED) {
                lesson.changeStatus(LessonStatus.CLOSED);
            }
        });
        exporter.exportQuietly(lessonId);
    }

    public void retry(Long lessonId) {
        record Retry(boolean regenerate, String prompt) {
        }
        Retry r = tx.execute(s -> {
            Lesson lesson = lessons.findById(lessonId).orElseThrow();
            if (lesson.getStatus() != LessonStatus.FAILED) {
                throw new IllegalStateException("Only failed lessons can be retried");
            }
            if (lesson.getQuestions().isEmpty()) {
                lesson.setClaudeSessionId(ClaudeRunner.newSessionId());
                lesson.changeStatus(LessonStatus.GENERATING);
                return new Retry(true, lessonPrompt(lesson));
            }
            lesson.changeStatus(LessonStatus.OPEN);
            return new Retry(false, null);
        });
        if (r.regenerate()) {
            worker.submit(() -> generate(lessonId, r.prompt()));
        }
    }

    /** Prompt to (re)generate a lesson, with the transcripts of its recorded classes when it has them. */
    private String lessonPrompt(Lesson lesson) {
        Course course = lesson.getCourse();
        if (lesson.getSourceKeys().isEmpty()) {
            return prompts.newLesson(course, lesson.getNumber(), today());
        }
        Syllabus syllabus = plans.syllabus(course)
                .orElseThrow(() -> new SyllabusException(SyllabusException.Reason.NOT_READY));
        List<Syllabus.Unit> units = lesson.getSourceKeys().stream().map(syllabus::byKey)
                .filter(java.util.Objects::nonNull).toList();
        if (units.isEmpty() || !units.stream().allMatch(Syllabus.Unit::ready)) {
            throw new SyllabusException(SyllabusException.Reason.NOT_READY);
        }
        return prompts.newSourceLesson(course, lesson.getNumber(), today(), units);
    }

    private void fail(Long lessonId, String step, RuntimeException e) {
        log.warn("Lesson {} {} failed: {}", lessonId, step, e.getMessage());
        tx.executeWithoutResult(s -> {
            Lesson lesson = lessons.findById(lessonId).orElseThrow(NoSuchElementException::new);
            messages.save(new LessonMessage(lesson, MessageRole.SYSTEM, "⚠️ " + safeMessage(e)));
            lesson.changeStatus(LessonStatus.FAILED);
        });
    }

    private static String safeMessage(RuntimeException e) {
        return e instanceof TeacherException ? e.getMessage() : "Unexpected error (see server log).";
    }

    private LocalDate today() {
        return LocalDate.now(clock);
    }

    static String clip(String s, int max) {
        if (s == null) {
            return "";
        }
        String t = s.strip();
        return t.length() <= max ? t : t.substring(0, max);
    }
}
