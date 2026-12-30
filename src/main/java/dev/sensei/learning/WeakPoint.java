package dev.sensei.learning;

import dev.sensei.course.Course;
import jakarta.persistence.*;
import java.time.Instant;

/**
 * Something the learner keeps getting wrong. It is "mastered" only after it is right in free
 * production (not in guided exercises) in two lessons in a row. A course may limit how many later
 * lessons review it: past that limit an unmastered point is parked ({@link Status#PRACTICE}) for
 * hands-on practice in the IDE and no longer comes back in the lessons.
 *
 * @author ricardogtx
 */
@Entity
public class WeakPoint {
    public enum Status { ACTIVE, MASTERED, PRACTICE }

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

    /** Later lessons that tested this point (the lesson that created it does not count). */
    private int reviews;
    private Instant updatedAt = Instant.now();

    protected WeakPoint() {
    }

    public WeakPoint(Course course, String title, String detailMarkdown, int priority) {
        this.course = course;
        this.title = title;
        this.detailMarkdown = detailMarkdown;
        this.priority = priority;
    }

    /** Records one lesson's free-production result for this point, with no review limit. */
    public void record(boolean rightInFreeProduction) {
        record(rightInFreeProduction, false, 0);
    }

    /**
     * Records one lesson's free-production result for this point.
     *
     * @param review     the result comes from a later lesson reviewing the point, not the one that created it
     * @param maxReviews reviews allowed before an unmastered point is parked for IDE practice (0 = no limit)
     */
    public void record(boolean rightInFreeProduction, boolean review, int maxReviews) {
        if (review) {
            reviews++;
        }
        streak = rightInFreeProduction ? streak + 1 : 0;
        if (streak >= 2) {
            status = Status.MASTERED;
        } else if (status == Status.PRACTICE || maxReviews > 0 && reviews >= maxReviews) {
            status = Status.PRACTICE;
        } else {
            status = Status.ACTIVE;
        }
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
    public int getReviews() { return reviews; }
    public Instant getUpdatedAt() { return updatedAt; }
}
