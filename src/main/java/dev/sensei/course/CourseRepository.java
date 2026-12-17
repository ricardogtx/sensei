package dev.sensei.course;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * @author ricardogtx
 */
public interface CourseRepository extends JpaRepository<Course, Long> {
    List<Course> findByActiveTrueOrderByPositionAsc();
    Optional<Course> findBySlug(String slug);
}
