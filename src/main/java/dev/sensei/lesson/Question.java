package dev.sensei.lesson;

import jakarta.persistence.*;
import java.util.ArrayList;
import java.util.List;

/**
 * @author ricardogtx
 */
@Entity
public class Question {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private Lesson lesson;
    private int position;
    private String section;
    @Enumerated(EnumType.STRING)
    private QuestionType type;
    private String promptMarkdown;
    /** JSON array of option strings (multiple choice only). */
    private String optionsJson;
    /** Expected answer; never sent to the browser before the learner submits. */
    private String answerKey;
    @OneToMany(mappedBy = "question", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("attempt ASC")
    private List<Answer> answers = new ArrayList<>();

    protected Question() {
    }

    public Question(int position, String section, QuestionType type, String promptMarkdown,
                    String optionsJson, String answerKey) {
        this.position = position;
        this.section = section;
        this.type = type;
        this.promptMarkdown = promptMarkdown;
        this.optionsJson = optionsJson;
        this.answerKey = answerKey;
    }

    void attachTo(Lesson lesson) { this.lesson = lesson; }

    public Answer addAnswer(String text) {
        Answer a = new Answer(this, answers.size() + 1, text);
        answers.add(a);
        return a;
    }

    public Answer latestAnswer() {
        return answers.isEmpty() ? null : answers.get(answers.size() - 1);
    }

    public Long getId() { return id; }
    public Lesson getLesson() { return lesson; }
    public int getPosition() { return position; }
    public String getSection() { return section; }
    public QuestionType getType() { return type; }
    public String getPromptMarkdown() { return promptMarkdown; }
    public String getOptionsJson() { return optionsJson; }
    public String getAnswerKey() { return answerKey; }
    public List<Answer> getAnswers() { return answers; }
}
