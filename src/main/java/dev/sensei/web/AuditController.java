package dev.sensei.web;

import dev.sensei.audit.AuditEventRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * @author ricardogtx
 */
@Controller
public class AuditController {

    private final AuditEventRepository events;

    public AuditController(AuditEventRepository events) {
        this.events = events;
    }

    @GetMapping("/audit")
    public String audit(Model model) {
        model.addAttribute("events", events.findAllByOrderByCreatedAtDesc(PageRequest.of(0, 300)));
        return "audit";
    }
}
