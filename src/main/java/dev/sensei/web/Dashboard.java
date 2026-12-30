package dev.sensei.web;

import dev.sensei.course.Course;
import dev.sensei.course.CourseRepository;
import dev.sensei.learning.VocabularyItemRepository;
import dev.sensei.learning.WeakPoint;
import dev.sensei.learning.WeakPointRepository;
import dev.sensei.lesson.Answer;
import dev.sensei.lesson.Lesson;
import dev.sensei.lesson.LessonRepository;
import dev.sensei.lesson.LessonStatus;
import dev.sensei.lesson.Question;
import dev.sensei.lesson.Verdict;
import dev.sensei.syllabus.CoursePlan;
import dev.sensei.syllabus.CoursePlan.Pace;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Numbers for the home dashboard. Scores use the FIRST attempt of each question, so rewrites never
 * inflate them: the chart shows what you knew when the lesson started.
 *
 * @author ricardogtx
 */
@Service
public class Dashboard {

    public record Score(int number, int percent, Long lessonId) {
    }

    public record CourseCard(Course course, int lessonsDone, List<Score> scores, int weakMastered, int weakTotal,
                             int vocabularyDue, Long currentLessonId, Integer currentLessonNumber, LessonStatus currentStatus,
                             Pace pace) {

        public Integer average() {
            return scores.isEmpty() ? null : (int) Math.round(scores.stream().mapToInt(Score::percent).average().orElse(0));
        }
    }

    private final CourseRepository courses;
    private final LessonRepository lessons;
    private final WeakPointRepository weakPoints;
    private final VocabularyItemRepository vocabulary;
    private final CoursePlan plans;
    private final Clock clock;

    public Dashboard(CourseRepository courses, LessonRepository lessons, WeakPointRepository weakPoints,
                     VocabularyItemRepository vocabulary, CoursePlan plans, Clock clock) {
        this.courses = courses;
        this.lessons = lessons;
        this.weakPoints = weakPoints;
        this.vocabulary = vocabulary;
        this.plans = plans;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<CourseCard> cards() {
        LocalDate today = LocalDate.now(clock);
        List<CourseCard> cards = new ArrayList<>();
        for (Course c : courses.findByActiveTrueOrderByPositionAsc()) {
            List<Lesson> all = lessons.findByCourseIdOrderByNumberDesc(c.getId());
            int done = (int) all.stream().filter(l -> l.getStatus() == LessonStatus.CORRECTED
                    || l.getStatus() == LessonStatus.CLOSED).count();
            List<Score> scores = new ArrayList<>();
            for (Lesson l : all) {
                if (scores.size() == 8) {
                    break;
                }
                Integer p = firstAttemptScore(l);
                if (p != null) {
                    scores.add(0, new Score(l.getNumber(), p, l.getId()));
                }
            }
            List<WeakPoint> wps = weakPoints.findByCourseIdOrderByStatusAscPriorityAsc(c.getId());
            int mastered = (int) wps.stream().filter(w -> w.getStatus() == WeakPoint.Status.MASTERED).count();
            int due = vocabulary.findByCourseIdAndNextReviewLessThanEqualOrderByNextReviewAsc(c.getId(), today).size();
            Lesson current = all.stream().filter(l -> l.getStatus() != LessonStatus.CLOSED).findFirst().orElse(null);
            cards.add(new CourseCard(c, done, scores, mastered, wps.size(), due,
                    current == null ? null : current.getId(), current == null ? null : current.getNumber(),
                    current == null ? null : current.getStatus(), plans.pace(c).orElse(null)));
        }
        return cards;
    }

    /** Percentage on the first attempt: right = 1, partial = ½; null when the lesson was not corrected. */
    static Integer firstAttemptScore(Lesson l) {
        double points = 0;
        int counted = 0;
        for (Question q : l.getQuestions()) {
            if (q.getAnswers().isEmpty()) {
                continue;
            }
            Answer first = q.getAnswers().get(0);
            Verdict v = first.getVerdict();
            if (v == null) {
                continue;
            }
            counted++;
            points += v == Verdict.CORRECT ? 1 : v == Verdict.PARTIAL ? 0.5 : 0;
        }
        return counted == 0 ? null : (int) Math.round(points * 100 / counted);
    }
}
