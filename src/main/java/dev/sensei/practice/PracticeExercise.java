package dev.sensei.practice;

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

/**
 * Optional hands-on exercise solved in the learner's IDE: a small Maven project written to the
 * course's practice directory, with a skeleton class and ready JUnit tests. It never blocks the
 * lessons and does not count in the pace.
 *
 * @author ricardogtx
 */
@Entity
public class PracticeExercise {

    public enum Status { GENERATING, READY, FAILING, PASSED, DONE, REVIEWING, ERROR }

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private Course course;

    private int number;
    private String title;
    private String topic;
    private String folder;
    private String className;

    @Enumerated(EnumType.STRING)
    private Status status = Status.GENERATING;

    private int testsRun;
    private int testsFailed;
    private String feedbackMarkdown;
    private String error;
    private Instant createdAt = Instant.now();
    private Instant updatedAt = Instant.now();

    protected PracticeExercise() {
    }

    public PracticeExercise(Course course, int number, String topic) {
        this.course = course;
        this.number = number;
        this.topic = topic;
        this.title = topic;
    }

    public void ready(String title, String folder, String className) {
        this.title = title;
        this.folder = folder;
        this.className = className;
        this.status = Status.READY;
        touch();
    }

    public void failed(String error) {
        this.error = error;
        this.status = Status.ERROR;
        touch();
    }

    /** Result read from the Maven test report. */
    public void tested(int run, int failed) {
        this.testsRun = run;
        this.testsFailed = failed;
        if (status != Status.DONE) {
            this.status = run > 0 && failed == 0 ? Status.PASSED : Status.FAILING;
        }
        touch();
    }

    public void done() {
        this.status = Status.DONE;
        touch();
    }

    public void reviewing() {
        this.status = Status.REVIEWING;
        touch();
    }

    public void reviewed(String feedbackMarkdown, Status back) {
        this.feedbackMarkdown = feedbackMarkdown;
        this.status = back;
        touch();
    }

    private void touch() {
        updatedAt = Instant.now();
    }

    public boolean busy() {
        return status == Status.GENERATING || status == Status.REVIEWING;
    }

    public Long getId() { return id; }
    public Course getCourse() { return course; }
    public int getNumber() { return number; }
    public String getTitle() { return title; }
    public String getTopic() { return topic; }
    public String getFolder() { return folder; }
    public String getClassName() { return className; }
    public Status getStatus() { return status; }
    public int getTestsRun() { return testsRun; }
    public int getTestsFailed() { return testsFailed; }
    public String getFeedbackMarkdown() { return feedbackMarkdown; }
    public String getError() { return error; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
