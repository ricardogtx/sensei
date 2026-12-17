package dev.sensei.learning;

import dev.sensei.course.Course;
import jakarta.persistence.*;
import java.time.Instant;

/**
 * Something the learner keeps getting wrong. It is "mastered" only after it is right in free
 * production (not in guided exercises) in two lessons in a row.
 *
 * @author ricardogtx
 */
@Entity
public class WeakPoint {
    public enum Status { ACTIVE, MASTERED }

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private Course course;
    private String title;
    private String detailMarkdown;
    private int priority;
    @Enumerated(EnumType.STRING)
    private Status status = Status.ACTIVE;
    private int streak;
    private Instant updatedAt = Instant.now();

    protected WeakPoint() {
    }

    public WeakPoint(Course course, String title, String detailMarkdown, int priority) {
        this.course = course;
        this.title = title;
        this.detailMarkdown = detailMarkdown;
        this.priority = priority;
    }

    /** Records one lesson's free-production result for this point. */
    public void record(boolean rightInFreeProduction) {
        streak = rightInFreeProduction ? streak + 1 : 0;
        status = streak >= 2 ? Status.MASTERED : Status.ACTIVE;
        updatedAt = Instant.now();
    }

    public void update(String detailMarkdown, int priority) {
        this.detailMarkdown = detailMarkdown;
        this.priority = priority;
        updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public Course getCourse() { return course; }
    public String getTitle() { return title; }
    public String getDetailMarkdown() { return detailMarkdown; }
    public int getPriority() { return priority; }
    public Status getStatus() { return status; }
    public int getStreak() { return streak; }
    public Instant getUpdatedAt() { return updatedAt; }
}
