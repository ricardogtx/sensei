package dev.sensei.lesson;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * @author ricardogtx
 */
public interface LessonMessageRepository extends JpaRepository<LessonMessage, Long> {
    List<LessonMessage> findByLessonIdOrderByCreatedAtAsc(Long lessonId);
}
