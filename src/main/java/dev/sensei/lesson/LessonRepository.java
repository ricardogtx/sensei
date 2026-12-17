package dev.sensei.lesson;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/**
 * @author ricardogtx
 */
public interface LessonRepository extends JpaRepository<Lesson, Long> {
    List<Lesson> findByCourseIdOrderByNumberDesc(Long courseId);

    @Query("select coalesce(max(l.number), 0) from Lesson l where l.course.id = ?1")
    int maxNumber(Long courseId);

    Optional<Lesson> findFirstByCourseIdAndStatusInOrderByNumberDesc(Long courseId, List<LessonStatus> statuses);
}
