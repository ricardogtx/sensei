package dev.sensei.web;

import dev.sensei.config.SenseiProperties;
import dev.sensei.learning.StudyStreak;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Home dashboard: streak, daily goal and one card per course.
 *
 * @author ricardogtx
 */
@Controller
public class HomeController {

    private final Dashboard dashboard;
    private final StudyStreak streak;
    private final SenseiProperties properties;

    public HomeController(Dashboard dashboard, StudyStreak streak, SenseiProperties properties) {
        this.dashboard = dashboard;
        this.streak = streak;
        this.properties = properties;
    }

    @GetMapping("/")
    public String home(Model model) {
        model.addAttribute("cards", dashboard.cards());
        model.addAttribute("streak", streak.status());
        model.addAttribute("mode", properties.mode());
        return "home";
    }
}
