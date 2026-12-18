package dev.sensei.learning;

import dev.sensei.course.Course;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import java.time.Instant;
import java.time.LocalDate;

/**
 * A study action on a given day (lesson answered, rewrite, review session, question to the teacher).
 *
 * @author ricardogtx
 */
@Entity
public class Activity {

    public enum Kind { LESSON, REWRITE, REVIEW, MESSAGE }

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private Course course;

    private LocalDate day;

    @Enumerated(EnumType.STRING)
    private Kind kind;

    private Instant createdAt = Instant.now();

    protected Activity() {
    }

    public Activity(Course course, LocalDate day, Kind kind) {
        this.course = course;
        this.day = day;
        this.kind = kind;
    }

    public LocalDate getDay() { return day; }
    public Kind getKind() { return kind; }
}
