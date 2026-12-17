package dev.sensei.lesson;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * @author ricardogtx
 */
@Entity
public class Answer {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private Question question;
    private int attempt;
    private String responseText;
    @Enumerated(EnumType.STRING)
    private Verdict verdict;
    private String feedbackMarkdown;
    private Instant submittedAt;
    private Instant correctedAt;

    protected Answer() {
    }

    Answer(Question question, int attempt, String responseText) {
        this.question = question;
        this.attempt = attempt;
        this.responseText = responseText;
        this.submittedAt = Instant.now();
    }

    public void grade(Verdict verdict, String feedbackMarkdown) {
        this.verdict = verdict;
        this.feedbackMarkdown = feedbackMarkdown;
        this.correctedAt = Instant.now();
    }

    public Long getId() { return id; }
    public Question getQuestion() { return question; }
    public int getAttempt() { return attempt; }
    public String getResponseText() { return responseText; }
    public Verdict getVerdict() { return verdict; }
    public String getFeedbackMarkdown() { return feedbackMarkdown; }
    public Instant getSubmittedAt() { return submittedAt; }
    public Instant getCorrectedAt() { return correctedAt; }
}
