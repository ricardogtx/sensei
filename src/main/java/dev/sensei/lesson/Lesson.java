package dev.sensei.lesson;

import dev.sensei.course.Course;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * @author ricardogtx
 */
@Entity
public class Lesson {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private Course course;
    private int number;
    private String title;
    private String topic;
    @Enumerated(EnumType.STRING)
    private LessonStatus status;
    private String introMarkdown;
    private String claudeSessionId;
    private String summaryMarkdown;
    /** Recorded classes this lesson replaces (syllabus keys, one per line); null for ordinary lessons. */
    private String sourceKeys;
    private Instant createdAt;
    private Instant updatedAt;
    @OneToMany(mappedBy = "lesson", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position ASC")
    private List<Question> questions = new ArrayList<>();

    protected Lesson() {
    }

    public Lesson(Course course, int number, String title) {
        this.course = course;
        this.number = number;
        this.title = title;
        this.status = LessonStatus.GENERATING;
        this.createdAt = Instant.now();
        this.updatedAt = this.createdAt;
    }

    public void addQuestion(Question q) {
        q.attachTo(this);
        questions.add(q);
    }

    public void changeStatus(LessonStatus newStatus) {
        this.status = newStatus;
        touch();
    }

    public void fillContent(String title, String topic, String introMarkdown) {
        this.title = title;
        this.topic = topic;
        this.introMarkdown = introMarkdown;
        touch();
    }

    public void setClaudeSessionId(String id) { this.claudeSessionId = id; touch(); }
    public void setSummaryMarkdown(String s) { this.summaryMarkdown = s; touch(); }
    public void setSourceKeys(java.util.List<String> keys) { this.sourceKeys = keys.isEmpty() ? null : String.join("\n", keys); }
    private void touch() { this.updatedAt = Instant.now(); }

    public Long getId() { return id; }
    public Course getCourse() { return course; }
    public int getNumber() { return number; }
    public String getTitle() { return title; }
    public String getTopic() { return topic; }
    public LessonStatus getStatus() { return status; }
    public String getIntroMarkdown() { return introMarkdown; }
    public String getClaudeSessionId() { return claudeSessionId; }
    public String getSummaryMarkdown() { return summaryMarkdown; }
    public java.util.List<String> getSourceKeys() {
        return sourceKeys == null ? java.util.List.of() : java.util.List.of(sourceKeys.split("\n"));
    }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public List<Question> getQuestions() { return questions; }
}
