package dev.sensei.learning;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * @author ricardogtx
 */
public interface WeakPointRepository extends JpaRepository<WeakPoint, Long> {
    List<WeakPoint> findByCourseIdOrderByStatusAscPriorityAsc(Long courseId);
    Optional<WeakPoint> findByCourseIdAndTitleIgnoreCase(Long courseId, String title);
}
