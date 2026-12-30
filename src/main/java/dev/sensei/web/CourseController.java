package dev.sensei.web;

import dev.sensei.course.Course;
import dev.sensei.course.CourseRepository;
import dev.sensei.learning.TargetErrorRepository;
import dev.sensei.learning.VocabularyItemRepository;
import dev.sensei.learning.WeakPointRepository;
import dev.sensei.lesson.LessonService;
import dev.sensei.lesson.SyllabusException;
import dev.sensei.syllabus.CoursePlan;
import java.time.Clock;
import java.time.LocalDate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.server.ResponseStatusException;

/**
 * @author ricardogtx
 */
@Controller
public class CourseController {

    private final CourseRepository courses;
    private final LessonQueries queries;
    private final LessonService lessons;
    private final WeakPointRepository weakPoints;
    private final VocabularyItemRepository vocabulary;
    private final TargetErrorRepository targetErrors;
    private final CoursePlan plans;
    private final PracticeController practice;
    private final Clock clock;

    public CourseController(CourseRepository courses, LessonQueries queries, LessonService lessons,
                            WeakPointRepository weakPoints, VocabularyItemRepository vocabulary,
                            TargetErrorRepository targetErrors, CoursePlan plans, PracticeController practice,
                            Clock clock) {
        this.courses = courses;
        this.queries = queries;
        this.lessons = lessons;
        this.weakPoints = weakPoints;
        this.vocabulary = vocabulary;
        this.targetErrors = targetErrors;
        this.plans = plans;
        this.practice = practice;
        this.clock = clock;
    }

    @GetMapping("/courses/{slug}")
    @Transactional(readOnly = true)
    public String course(@PathVariable String slug, Model model) {
        Course course = find(slug);
        LocalDate today = LocalDate.now(clock);
        model.addAttribute("course", course);
        model.addAttribute("pace", plans.pace(course).orElse(null));
        model.addAttribute("lessons", queries.summaries(course.getId()));
        model.addAttribute("weakPoints", weakPoints.findByCourseIdOrderByStatusAscPriorityAsc(course.getId()));
        model.addAttribute("dueVocabulary",
                vocabulary.findByCourseIdAndNextReviewLessThanEqualOrderByNextReviewAsc(course.getId(), today));
        model.addAttribute("vocabularyByDate", vocabulary.findByCourseIdOrderByNextReviewAscTermAsc(course.getId())
                .stream().collect(java.util.stream.Collectors.groupingBy(
                        dev.sensei.learning.VocabularyItem::getNextReview,
                        java.util.TreeMap::new, java.util.stream.Collectors.toList())));
        model.addAttribute("targetErrors", targetErrors.findByCourseIdAndActiveTrueOrderByPriorityDescIdAsc(course.getId()));
        practice.fill(course, model);
        return "course";
    }

    @PostMapping("/courses/{slug}/lessons")
    public String newLesson(@PathVariable String slug) {
        find(slug);
        try {
            Long id = lessons.startLesson(slug);
            return "redirect:/lessons/" + id;
        } catch (SyllabusException e) {
            return "redirect:/courses/" + slug + "?syllabus=" + e.reason().name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    private Course find(String slug) {
        return courses.findBySlug(slug).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }
}
