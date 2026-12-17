package dev.sensei.audit;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * Everything the teacher process tried to do with tools, and what was decided.
 *
 * @author ricardogtx
 */
@Entity
public class AuditEvent {
    public enum Kind { SESSION_START, TOOL_REQUEST, TOOL_DECISION, OUTPUT_REJECTED, LOOKUP, ERROR }
    public enum Decision { ALLOWED, DENIED, BLOCKED, APPROVED_BY_USER, REJECTED_BY_USER }

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long lessonId;
    private Instant createdAt = Instant.now();
    @Enumerated(EnumType.STRING)
    private Kind kind;
    private String toolName;
    private String detail;
    @Enumerated(EnumType.STRING)
    private Decision decision;

    protected AuditEvent() {
    }

    public AuditEvent(Long lessonId, Kind kind, String toolName, String detail, Decision decision) {
        this.lessonId = lessonId;
        this.kind = kind;
        this.toolName = toolName;
        this.detail = detail;
        this.decision = decision;
    }

    public Long getId() { return id; }
    public Long getLessonId() { return lessonId; }
    public Instant getCreatedAt() { return createdAt; }
    public Kind getKind() { return kind; }
    public String getToolName() { return toolName; }
    public String getDetail() { return detail; }
    public Decision getDecision() { return decision; }
}
