package dev.sensei.audit;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Writes audit events in their own transaction, so they survive a failed lesson operation.
 *
 * @author ricardogtx
 */
@Service
public class AuditLog {
    private static final int MAX_DETAIL = 4000;
    private final AuditEventRepository repository;

    public AuditLog(AuditEventRepository repository) {
        this.repository = repository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(Long lessonId, AuditEvent.Kind kind, String tool, String detail, AuditEvent.Decision decision) {
        String d = detail == null ? null : (detail.length() > MAX_DETAIL ? detail.substring(0, MAX_DETAIL) + "…" : detail);
        repository.save(new AuditEvent(lessonId, kind, tool, d, decision));
    }
}
