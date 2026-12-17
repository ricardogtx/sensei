package dev.sensei.learning;

import dev.sensei.course.Course;
import jakarta.persistence.*;

/**
 * Entry of the learner's cheat sheet: what they tend to write, the right form, the rule.
 *
 * @author ricardogtx
 */
@Entity
public class TargetError {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private Course course;
    private String wrongForm;
    private String rightForm;
    private String rule;
    /** Top-priority errors are drilled in every warm-up. */
    private boolean priority;
    private boolean active = true;

    protected TargetError() {
    }

    public TargetError(Course course, String wrongForm, String rightForm, String rule, boolean priority) {
        this.course = course;
        this.wrongForm = wrongForm;
        this.rightForm = rightForm;
        this.rule = rule;
        this.priority = priority;
    }

    public void deactivate() { this.active = false; }

    public Long getId() { return id; }
    public Course getCourse() { return course; }
    public String getWrongForm() { return wrongForm; }
    public String getRightForm() { return rightForm; }
    public String getRule() { return rule; }
    public boolean isPriority() { return priority; }
    public boolean isActive() { return active; }
}
