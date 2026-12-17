package dev.sensei.learning;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * @author ricardogtx
 */
public interface TargetErrorRepository extends JpaRepository<TargetError, Long> {
    List<TargetError> findByCourseIdAndActiveTrueOrderByPriorityDescIdAsc(Long courseId);
}
