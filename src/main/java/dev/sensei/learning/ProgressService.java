package dev.sensei.learning;

import dev.sensei.course.Course;
import dev.sensei.lesson.TeacherOutputs.ProgressUpdate;
import dev.sensei.lesson.TeacherOutputs.TargetErrorUpdate;
import dev.sensei.lesson.TeacherOutputs.VocabularyUpdate;
import dev.sensei.lesson.TeacherOutputs.WeakPointUpdate;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Applies the teacher's progress update. The teacher proposes; the rules (spaced repetition
 * intervals, "mastered" after two right free productions in a row) are enforced here, in code.
 *
 * @author ricardogtx
 */
@Service
public class ProgressService {

    private final WeakPointRepository weakPoints;
    private final VocabularyItemRepository vocabulary;
    private final TargetErrorRepository targetErrors;

    public ProgressService(WeakPointRepository weakPoints, VocabularyItemRepository vocabulary,
                           TargetErrorRepository targetErrors) {
        this.weakPoints = weakPoints;
        this.vocabulary = vocabulary;
        this.targetErrors = targetErrors;
    }

    @Transactional
    public void apply(Course course, ProgressUpdate update, LocalDate today) {
        if (update == null) {
            return;
        }
        for (WeakPointUpdate w : nullSafe(update.weakPoints())) {
            WeakPoint wp = weakPoints.findByCourseIdAndTitleIgnoreCase(course.getId(), w.title().trim())
                    .orElseGet(() -> weakPoints.save(new WeakPoint(course, w.title().trim(), w.detailMarkdown(), w.priority())));
            wp.update(w.detailMarkdown(), w.priority());
            switch (w.freeProduction().toUpperCase(Locale.ROOT)) {
                case "RIGHT" -> wp.record(true);
                case "WRONG" -> wp.record(false);
                default -> { }
            }
        }
        for (VocabularyUpdate v : nullSafe(update.vocabulary())) {
            String term = v.term().trim();
            var existing = vocabulary.findByCourseIdAndTermIgnoreCase(course.getId(), term);
            if (existing.isEmpty()) {
                vocabulary.save(new VocabularyItem(course, term, v.meaning(), today.plusDays(1)));
                continue;
            }
            VocabularyItem item = existing.get();
            switch (v.result().toUpperCase(Locale.ROOT)) {
                case "REMEMBERED" -> item.review(true, today);
                case "FORGOTTEN" -> item.review(false, today);
                default -> item.updateMeaning(v.meaning());
            }
        }
        List<TargetError> current = targetErrors.findByCourseIdAndActiveTrueOrderByPriorityDescIdAsc(course.getId());
        for (TargetErrorUpdate t : nullSafe(update.targetErrors())) {
            boolean known = current.stream().anyMatch(e -> e.getWrongForm().equalsIgnoreCase(t.wrongForm().trim()));
            if (!known) {
                targetErrors.save(new TargetError(course, t.wrongForm().trim(), t.rightForm().trim(), t.rule(), t.priority()));
            }
        }
    }

    private static <T> List<T> nullSafe(List<T> list) {
        return list == null ? List.of() : list;
    }
}
