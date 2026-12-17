package dev.sensei.lesson;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * @author ricardogtx
 */
@Entity
public class LessonMessage {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private Lesson lesson;
    @Enumerated(EnumType.STRING)
    private MessageRole role;
    private String contentMarkdown;
    private Instant createdAt;

    protected LessonMessage() {
    }

    public LessonMessage(Lesson lesson, MessageRole role, String contentMarkdown) {
        this.lesson = lesson;
        this.role = role;
        this.contentMarkdown = contentMarkdown;
        this.createdAt = Instant.now();
    }

    public Long getId() { return id; }
    public Lesson getLesson() { return lesson; }
    public MessageRole getRole() { return role; }
    public String getContentMarkdown() { return contentMarkdown; }
    public Instant getCreatedAt() { return createdAt; }
}
