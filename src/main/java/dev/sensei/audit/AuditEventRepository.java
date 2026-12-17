package dev.sensei.audit;

import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * @author ricardogtx
 */
public interface AuditEventRepository extends JpaRepository<AuditEvent, Long> {
    List<AuditEvent> findAllByOrderByCreatedAtDesc(Pageable page);
    List<AuditEvent> findByLessonIdOrderByCreatedAtAsc(Long lessonId);
}
