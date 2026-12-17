package dev.sensei.learning;

import dev.sensei.course.Course;
import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;

/**
 * Spaced repetition item. Intervals grow 1 → 3 → 7 → 14 → 30 days; a miss resets to 1.
 *
 * @author ricardogtx
 */
@Entity
public class VocabularyItem {
    static final int[] INTERVALS = {1, 3, 7, 14, 30};

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private Course course;
    private String term;
    private String meaning;
    private LocalDate nextReview;
    private int intervalDays = 1;
    private Instant createdAt = Instant.now();

    protected VocabularyItem() {
    }

    public VocabularyItem(Course course, String term, String meaning, LocalDate nextReview) {
        this.course = course;
        this.term = term;
        this.meaning = meaning;
        this.nextReview = nextReview;
    }

    public void review(boolean remembered, LocalDate today) {
        intervalDays = remembered ? next(intervalDays) : 1;
        nextReview = today.plusDays(intervalDays);
    }

    public void updateMeaning(String meaning) {
        this.meaning = meaning;
    }

    static int next(int current) {
        for (int i : INTERVALS) {
            if (i > current) {
                return i;
            }
        }
        return INTERVALS[INTERVALS.length - 1];
    }

    public boolean isDue(LocalDate today) { return !nextReview.isAfter(today); }

    public Long getId() { return id; }
    public Course getCourse() { return course; }
    public String getTerm() { return term; }
    public String getMeaning() { return meaning; }
    public LocalDate getNextReview() { return nextReview; }
    public int getIntervalDays() { return intervalDays; }
    public Instant getCreatedAt() { return createdAt; }
}
