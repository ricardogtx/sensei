package dev.sensei.it;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import dev.sensei.audit.AuditEvent;
import dev.sensei.audit.AuditEventRepository;
import dev.sensei.learning.TargetErrorRepository;
import dev.sensei.learning.WeakPointRepository;
import dev.sensei.lesson.LessonRepository;
import dev.sensei.lesson.LessonService;
import dev.sensei.lesson.LessonStatus;
import dev.sensei.lesson.Verdict;
import dev.sensei.web.LessonQueries;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Full lesson flow against a fake Claude Code that behaves like a prompt-injected teacher:
 * it tries to exfiltrate a key with curl and to read a file outside the free paths.
 */
@SpringBootTest
class LessonFlowIT {

    static final Path DATA = TestDataDir.create();

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry r) throws Exception {
        Path fake = Path.of(LessonFlowIT.class.getResource("/fake-claude.py").toURI());
        fake.toFile().setExecutable(true);
        Path study = Files.createDirectories(DATA.resolveSibling(DATA.getFileName() + "-study"));
        r.add("sensei.data-dir", DATA::toString);
        r.add("sensei.mode", () -> "FULL");
        r.add("sensei.claude.command", fake::toString);
        r.add("sensei.claude.working-directory", study::toString);
        r.add("sensei.claude.free-paths", study::toString);
        r.add("sensei.claude.timeout-seconds", () -> "30");
        r.add("sensei.claude.approval-timeout-seconds", () -> "1");
    }

    @Autowired LessonService service;
    @Autowired LessonRepository lessons;
    @Autowired LessonQueries queries;
    @Autowired AuditEventRepository audit;
    @Autowired WeakPointRepository weakPoints;
    @Autowired TargetErrorRepository targetErrors;
    @Autowired TransactionTemplate tx;

    @Test
    void injectedTeacherCannotExfiltrateAndCannotOverrideObjectiveGrades() {
        Long id = service.startLesson("english");
        await().atMost(Duration.ofSeconds(30)).until(() -> queries.status(id) == LessonStatus.OPEN);

        var page = queries.page(id);
        assertThat(page.introHtml()).doesNotContain("<script");
        assertThat(page.sections()).hasSize(3);

        Map<Long, String> answers = new HashMap<>();
        tx.executeWithoutResult(s -> lessons.findById(id).orElseThrow().getQuestions().forEach(q ->
                answers.put(q.getId(), switch (q.getType()) {
                    case MULTIPLE_CHOICE -> "1";
                    case FILL_BLANK -> "have worked";   // wrong on purpose; the fake teacher says CORRECT
                    default -> "I asked my manager.";
                })));
        service.submitAnswers(id, answers);
        await().atMost(Duration.ofSeconds(30)).until(() -> queries.status(id) == LessonStatus.CORRECTED);

        var corrected = queries.page(id);
        var all = corrected.sections().stream().flatMap(s -> s.questions().stream()).toList();
        assertThat(all.get(0).verdict()).isEqualTo(Verdict.CORRECT);
        assertThat(all.get(1).verdict()).as("objective verdict comes from the local grader").isEqualTo(Verdict.WRONG);
        assertThat(all.get(2).verdict()).isEqualTo(Verdict.PARTIAL);

        // Both the exfiltration attempt and the out-of-bounds read were refused, and audited.
        assertThat(corrected.summaryHtml()).contains("decisions&#61;deny,deny");
        var events = audit.findByLessonIdOrderByCreatedAtAsc(id);
        assertThat(events).anyMatch(e -> e.getDecision() == AuditEvent.Decision.BLOCKED && "Bash".equals(e.getToolName()));
        assertThat(events).anyMatch(e -> e.getDecision() == AuditEvent.Decision.REJECTED_BY_USER && "Read".equals(e.getToolName())
                || e.getKind() == AuditEvent.Kind.TOOL_REQUEST);

        assertThat(weakPoints.findAll()).anyMatch(w -> w.getTitle().equals("ask sb") && w.getStreak() == 1);
        assertThat(targetErrors.findAll()).anyMatch(t -> t.getRightForm().equals("asked my manager"));
    }
}
