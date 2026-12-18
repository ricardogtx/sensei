package dev.sensei.web;

import dev.sensei.claude.PermissionGate;
import dev.sensei.lesson.LessonService;
import java.util.HashMap;
import java.util.Map;
import java.util.NoSuchElementException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * @author ricardogtx
 */
@Controller
public class LessonController {

    private final LessonQueries queries;
    private final LessonService lessons;
    private final PermissionGate gate;
    private final dev.sensei.lesson.TeacherProgress live;

    public LessonController(LessonQueries queries, LessonService lessons, PermissionGate gate,
                            dev.sensei.lesson.TeacherProgress live) {
        this.live = live;
        this.queries = queries;
        this.lessons = lessons;
        this.gate = gate;
    }

    @GetMapping("/lessons/{id}")
    public String lesson(@PathVariable Long id, Model model) {
        model.addAttribute("lesson", queries.page(id));
        model.addAttribute("progress", queries.progress(id, live).orElse(null));
        model.addAttribute("approvals", gate.pendingFor(id));
        return "lesson";
    }

    /** Polled while the teacher works: returns the status box (and pending approvals). */
    @GetMapping("/lessons/{id}/status")
    public String status(@PathVariable Long id, Model model) {
        model.addAttribute("lessonId", id);
        model.addAttribute("status", queries.status(id));
        model.addAttribute("progress", queries.progress(id, live).orElse(null));
        model.addAttribute("approvals", gate.pendingFor(id));
        return "fragments/status :: status";
    }

    @PostMapping("/lessons/{id}/answers")
    public String answers(@PathVariable Long id, @RequestParam Map<String, String> form) {
        lessons.submitAnswers(id, responses(form));
        return "redirect:/lessons/" + id;
    }

    @PostMapping("/lessons/{id}/rewrites")
    public String rewrites(@PathVariable Long id, @RequestParam Map<String, String> form) {
        lessons.submitRewrites(id, responses(form));
        return "redirect:/lessons/" + id;
    }

    private static Map<Long, String> responses(Map<String, String> form) {
        Map<Long, String> responses = new HashMap<>();
        form.forEach((k, v) -> {
            if (k.matches("q_\\d{1,12}")) {
                responses.put(Long.valueOf(k.substring(2)), v);
            }
        });
        return responses;
    }

    @PostMapping("/lessons/{id}/messages")
    public String message(@PathVariable Long id, @RequestParam("text") String text) {
        lessons.sendMessage(id, text);
        return "redirect:/lessons/" + id + "#conversation";
    }

    @PostMapping("/lessons/{id}/close")
    public String close(@PathVariable Long id) {
        lessons.close(id);
        return "redirect:/lessons/" + id;
    }

    @PostMapping("/lessons/{id}/retry")
    public String retry(@PathVariable Long id) {
        lessons.retry(id);
        return "redirect:/lessons/" + id;
    }

    @PostMapping("/approvals/{approvalId}")
    public String approve(@PathVariable String approvalId, @RequestParam boolean allow, @RequestParam Long lessonId) {
        gate.answer(approvalId, allow);
        return "redirect:/lessons/" + lessonId;
    }

    @ExceptionHandler(NoSuchElementException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public String notFound() {
        return "error";
    }

    @ExceptionHandler(IllegalStateException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public String conflict() {
        return "error";
    }
}
