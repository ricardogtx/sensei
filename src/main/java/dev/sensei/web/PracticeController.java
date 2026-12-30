package dev.sensei.web;

import dev.sensei.course.Course;
import dev.sensei.course.CourseRepository;
import dev.sensei.practice.PracticeExercise;
import dev.sensei.practice.PracticeExerciseRepository;
import dev.sensei.practice.PracticeService;
import dev.sensei.render.MarkdownRenderer;
import dev.sensei.syllabus.CoursePlan;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.server.ResponseStatusException;

/**
 * The optional "practice in the IDE" card of a course page.
 *
 * @author ricardogtx
 */
@Controller
public class PracticeController {

    /** One exercise as shown on the page (feedback already sanitized). */
    public record ExerciseView(Long id, int number, String title, String topic, String folder, String path,
                               PracticeExercise.Status status, int testsRun, int testsFailed, String feedbackHtml,
                               String error) {
    }

    private final CourseRepository courses;
    private final PracticeExerciseRepository exercises;
    private final PracticeService practice;
    private final CoursePlan plans;
    private final MarkdownRenderer markdown;

    public PracticeController(CourseRepository courses, PracticeExerciseRepository exercises, PracticeService practice,
                              CoursePlan plans, MarkdownRenderer markdown) {
        this.courses = courses;
        this.exercises = exercises;
        this.practice = practice;
        this.plans = plans;
        this.markdown = markdown;
    }

    @GetMapping("/courses/{slug}/practice")
    @Transactional(readOnly = true)
    public String card(@PathVariable String slug, Model model) {
        Course course = find(slug);
        fill(course, model);
        return "fragments/practice :: practice";
    }

    @PostMapping("/courses/{slug}/practice")
    public String generate(@PathVariable String slug) {
        find(slug);
        practice.generate(slug);
        return "redirect:/courses/" + slug + "#practice";
    }

    @PostMapping("/courses/{slug}/practice/{id}/check")
    public String check(@PathVariable String slug, @PathVariable Long id) {
        owned(slug, id);
        boolean found = practice.check(id);
        return "redirect:/courses/" + slug + (found ? "" : "?practice=no_report") + "#practice";
    }

    @PostMapping("/courses/{slug}/practice/{id}/done")
    public String done(@PathVariable String slug, @PathVariable Long id) {
        owned(slug, id);
        practice.markDone(id);
        return "redirect:/courses/" + slug + "#practice";
    }

    @PostMapping("/courses/{slug}/practice/{id}/review")
    public String review(@PathVariable String slug, @PathVariable Long id) {
        owned(slug, id);
        boolean started = practice.review(id);
        return "redirect:/courses/" + slug + (started ? "" : "?practice=no_solution") + "#practice";
    }

    /** Model attributes of the card, shared with the course page. */
    void fill(Course course, Model model) {
        boolean enabled = practice.enabled(course);
        List<ExerciseView> views = enabled ? practice.list(course).stream().map(e -> view(course, e)).toList() : List.of();
        model.addAttribute("practiceEnabled", enabled);
        model.addAttribute("practiceSlug", course.getSlug());
        model.addAttribute("practiceDir", enabled ? plans.practiceDir(course).map(Object::toString).orElse("") : "");
        model.addAttribute("exercises", views);
        model.addAttribute("practiceBusy", views.stream().anyMatch(v ->
                v.status() == PracticeExercise.Status.GENERATING || v.status() == PracticeExercise.Status.REVIEWING));
    }

    private ExerciseView view(Course course, PracticeExercise e) {
        String path = e.getFolder() == null ? null
                : plans.practiceDir(course).map(d -> d.resolve(e.getFolder()).toString()).orElse(null);
        return new ExerciseView(e.getId(), e.getNumber(), e.getTitle(), e.getTopic(), e.getFolder(), path, e.getStatus(),
                e.getTestsRun(), e.getTestsFailed(),
                e.getFeedbackMarkdown() == null ? null : markdown.toSafeHtml(e.getFeedbackMarkdown()), e.getError());
    }

    private void owned(String slug, Long id) {
        Course course = find(slug);
        PracticeExercise e = exercises.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (!e.getCourse().getId().equals(course.getId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }

    private Course find(String slug) {
        return courses.findBySlug(slug).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }
}
