package dev.sensei.web;

import dev.sensei.course.Course;
import dev.sensei.course.CourseRepository;
import dev.sensei.learning.Activity;
import dev.sensei.learning.StudyStreak;
import dev.sensei.learning.VocabularyItem;
import dev.sensei.learning.VocabularyItemRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

/**
 * Flashcards for the vocabulary that is due (spaced repetition, no model call, no tokens).
 *
 * @author ricardogtx
 */
@Controller
public class ReviewController {

    private final CourseRepository courses;
    private final VocabularyItemRepository vocabulary;
    private final StudyStreak streak;
    private final Clock clock;

    public ReviewController(CourseRepository courses, VocabularyItemRepository vocabulary, StudyStreak streak, Clock clock) {
        this.courses = courses;
        this.vocabulary = vocabulary;
        this.streak = streak;
        this.clock = clock;
    }

    @GetMapping("/courses/{slug}/review")
    @Transactional(readOnly = true)
    public String card(@PathVariable String slug, @RequestParam(defaultValue = "0") int done, Model model) {
        Course course = find(slug);
        List<VocabularyItem> due = vocabulary.findByCourseIdAndNextReviewLessThanEqualOrderByNextReviewAsc(
                course.getId(), LocalDate.now(clock));
        model.addAttribute("course", course);
        model.addAttribute("card", due.isEmpty() ? null : due.get(0));
        model.addAttribute("remaining", due.size());
        model.addAttribute("done", Math.max(0, done));
        return "review";
    }

    @PostMapping("/courses/{slug}/review/{itemId}")
    @Transactional
    public String answer(@PathVariable String slug, @PathVariable Long itemId, @RequestParam boolean remembered,
                         @RequestParam(defaultValue = "0") int done) {
        Course course = find(slug);
        VocabularyItem item = vocabulary.findById(itemId)
                .filter(v -> v.getCourse().getId().equals(course.getId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        item.review(remembered, LocalDate.now(clock));
        if (done == 0) {
            streak.record(course, Activity.Kind.REVIEW);
        }
        return "redirect:/courses/" + slug + "/review?done=" + (Math.max(0, done) + 1);
    }

    private Course find(String slug) {
        return courses.findBySlug(slug).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }
}
