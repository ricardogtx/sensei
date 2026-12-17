package dev.sensei.web;

import dev.sensei.config.SenseiProperties;
import dev.sensei.course.CourseRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * @author ricardogtx
 */
@Controller
public class HomeController {

    private final CourseRepository courses;
    private final SenseiProperties properties;

    public HomeController(CourseRepository courses, SenseiProperties properties) {
        this.courses = courses;
        this.properties = properties;
    }

    @GetMapping("/")
    public String home(Model model) {
        model.addAttribute("courses", courses.findByActiveTrueOrderByPositionAsc());
        model.addAttribute("mode", properties.mode());
        return "home";
    }
}
