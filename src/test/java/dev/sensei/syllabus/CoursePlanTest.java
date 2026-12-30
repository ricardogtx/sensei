package dev.sensei.syllabus;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * @author ricardogtx
 */
class CoursePlanTest {

    final Syllabus syllabus = Syllabus.parse(List.of(
            "1\tA\tc1\t60\t1.srt", "2\tA\tc2\t30\t2.srt", "3\tB\tc3\t90\t3.srt"), Path.of("/tmp/none"));

    @Test
    void computesWhatIsLeftAndTheDailyPace() {
        CoursePlan.Pace p = CoursePlan.compute(syllabus, Set.of("1"), LocalDate.of(2027, 1, 10),
                LocalDate.of(2027, 1, 1), syllabus.next(Set.of("1"), 15));
        assertThat(p.classesDone()).isEqualTo(1);
        assertThat(p.minutesLeft()).isEqualTo(120);
        assertThat(p.daysLeft()).isEqualTo(10);
        assertThat(p.minutesPerDay()).isEqualTo(12);
        assertThat(p.percent()).isEqualTo(33);
        assertThat(p.next()).isEqualTo("A · c2");
        assertThat(p.nextReady()).isFalse();
    }

    @Test
    void withoutDeadlineThereIsNoDailyPace() {
        CoursePlan.Pace p = CoursePlan.compute(syllabus, Set.of(), null, LocalDate.of(2027, 1, 1), List.of());
        assertThat(p.minutesPerDay()).isNull();
        assertThat(p.next()).isNull();
    }

    @Test
    void pastDeadlineStillAsksForEverythingToday() {
        CoursePlan.Pace p = CoursePlan.compute(syllabus, Set.of(), LocalDate.of(2026, 12, 1),
                LocalDate.of(2027, 1, 1), List.of());
        assertThat(p.daysLeft()).isEqualTo(1);
        assertThat(p.minutesPerDay()).isEqualTo(180);
    }

    @Test
    void rewritesStopAtTheCourseLimit() {
        assertThat(CoursePlan.rewriteAllowed(1, 2)).isTrue();   // first answer, no rewrite yet
        assertThat(CoursePlan.rewriteAllowed(2, 2)).isTrue();   // one rewrite done
        assertThat(CoursePlan.rewriteAllowed(3, 2)).isFalse();  // two rewrites done
        assertThat(CoursePlan.rewriteAllowed(9, 0)).isTrue();   // 0 = no limit
    }
}
