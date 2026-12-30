package dev.sensei.practice;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * @author ricardogtx
 */
public interface PracticeExerciseRepository extends JpaRepository<PracticeExercise, Long> {

    List<PracticeExercise> findByCourseIdOrderByNumberDesc(Long courseId);

    int countByCourseId(Long courseId);
}
