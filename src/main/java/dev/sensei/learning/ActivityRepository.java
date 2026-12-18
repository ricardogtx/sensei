package dev.sensei.learning;

import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/**
 * @author ricardogtx
 */
public interface ActivityRepository extends JpaRepository<Activity, Long> {

    @Query("select distinct a.day from Activity a where a.day >= ?1 order by a.day desc")
    List<LocalDate> daysSince(LocalDate from);
}
