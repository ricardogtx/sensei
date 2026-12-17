package dev.sensei.learning;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * @author ricardogtx
 */
public interface VocabularyItemRepository extends JpaRepository<VocabularyItem, Long> {
    List<VocabularyItem> findByCourseIdOrderByNextReviewAscTermAsc(Long courseId);
    List<VocabularyItem> findByCourseIdAndNextReviewLessThanEqualOrderByNextReviewAsc(Long courseId, LocalDate day);
    Optional<VocabularyItem> findByCourseIdAndTermIgnoreCase(Long courseId, String term);
}
