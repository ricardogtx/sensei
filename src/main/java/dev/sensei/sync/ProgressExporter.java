package dev.sensei.sync;

import dev.sensei.config.DataDirectory;
import dev.sensei.config.SenseiProperties;
import dev.sensei.course.Course;
import dev.sensei.learning.TargetError;
import dev.sensei.learning.TargetErrorRepository;
import dev.sensei.learning.VocabularyItem;
import dev.sensei.learning.VocabularyItemRepository;
import dev.sensei.learning.WeakPoint;
import dev.sensei.learning.WeakPointRepository;
import dev.sensei.lesson.Lesson;
import dev.sensei.lesson.LessonRepository;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Writes a Markdown snapshot of a course's progress to a configured file, so tools outside
 * sensei (e.g. a Claude Code chat with a teaching skill) see the same state. The database stays
 * the source of truth; the file is overwritten atomically.
 *
 * @author ricardogtx
 */
@Service
public class ProgressExporter {

    private static final Logger log = LoggerFactory.getLogger(ProgressExporter.class);

    private final SenseiProperties properties;
    private final LessonRepository lessons;
    private final WeakPointRepository weakPoints;
    private final TargetErrorRepository targetErrors;
    private final VocabularyItemRepository vocabulary;
    private final TransactionTemplate tx;

    public ProgressExporter(SenseiProperties properties, LessonRepository lessons, WeakPointRepository weakPoints,
                            TargetErrorRepository targetErrors, VocabularyItemRepository vocabulary, TransactionTemplate tx) {
        this.properties = properties;
        this.lessons = lessons;
        this.weakPoints = weakPoints;
        this.targetErrors = targetErrors;
        this.vocabulary = vocabulary;
        this.tx = tx;
    }

    public void exportQuietly(Long lessonId) {
        try {
            tx.executeWithoutResult(s -> {
                Course course = lessons.findById(lessonId).orElseThrow().getCourse();
                Path target = properties.exportsOrEmpty().get(course.getSlug());
                if (target != null) {
                    write(target, render(course));
                }
            });
        } catch (RuntimeException e) {
            log.warn("Progress export failed: {}", e.getMessage());
        }
    }

    String render(Course course) {
        StringBuilder sb = new StringBuilder();
        sb.append("# ").append(course.getName()).append(" — progress (exported by sensei)\n\n")
                .append("> Generated on ").append(LocalDate.now()).append(". The sensei database is the source of truth; ")
                .append("edits to this file are overwritten.\n\n");
        sb.append("## Weak points\n");
        for (WeakPoint w : weakPoints.findByCourseIdOrderByStatusAscPriorityAsc(course.getId())) {
            sb.append("- **").append(w.getTitle()).append("** (").append(w.getStatus()).append(", priority ")
                    .append(w.getPriority()).append(", streak ").append(w.getStreak()).append(")");
            if (w.getDetailMarkdown() != null && !w.getDetailMarkdown().isBlank()) {
                sb.append(": ").append(w.getDetailMarkdown().replace("\n", " "));
            }
            sb.append("\n");
        }
        sb.append("\n## Cheat sheet (target errors)\n| Wrong | Right | Rule |\n|---|---|---|\n");
        for (TargetError t : targetErrors.findByCourseIdAndActiveTrueOrderByPriorityDescIdAsc(course.getId())) {
            sb.append("| ").append(t.isPriority() ? "🎯 " : "").append(cell(t.getWrongForm())).append(" | ")
                    .append(cell(t.getRightForm())).append(" | ").append(cell(t.getRule())).append(" |\n");
        }
        sb.append("\n## Vocabulary\n| Term | Meaning | Next review |\n|---|---|---|\n");
        for (VocabularyItem v : vocabulary.findByCourseIdOrderByNextReviewAscTermAsc(course.getId())) {
            sb.append("| ").append(cell(v.getTerm())).append(" | ").append(cell(v.getMeaning())).append(" | ")
                    .append(v.getNextReview()).append(" |\n");
        }
        sb.append("\n## Lessons\n");
        for (Lesson l : lessons.findByCourseIdOrderByNumberDesc(course.getId())) {
            sb.append("- #").append(l.getNumber()).append(" ").append(l.getCreatedAt().toString(), 0, 10).append(" — ")
                    .append(l.getTitle()).append(" (").append(l.getStatus()).append(")\n");
        }
        return sb.toString();
    }

    private static String cell(String s) {
        return s == null ? "" : s.replace("|", "\\|").replace("\n", " ");
    }

    private static void write(Path target, String content) {
        try {
            Files.createDirectories(target.toAbsolutePath().getParent());
            Path tmp = Files.createTempFile(target.toAbsolutePath().getParent(), ".sensei-export", ".tmp");
            Files.writeString(tmp, content, StandardCharsets.UTF_8);
            DataDirectory.restrictToOwner(tmp, "rw-------");
            Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }
}
