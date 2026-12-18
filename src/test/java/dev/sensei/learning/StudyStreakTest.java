package dev.sensei.learning;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * @author ricardogtx
 */
class StudyStreakTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 17);

    @Test
    void countsConsecutiveDaysIncludingToday() {
        var s = StudyStreak.compute(Set.of(TODAY, TODAY.minusDays(1), TODAY.minusDays(2), TODAY.minusDays(4)), TODAY);
        assertThat(s.days()).isEqualTo(3);
        assertThat(s.doneToday()).isTrue();
        assertThat(s.lastWeek()).containsExactly(false, false, true, false, true, true, true);
    }

    @Test
    void todayWithoutActivityDoesNotBreakTheStreakYet() {
        var s = StudyStreak.compute(Set.of(TODAY.minusDays(1), TODAY.minusDays(2)), TODAY);
        assertThat(s.days()).isEqualTo(2);
        assertThat(s.doneToday()).isFalse();
    }

    @Test
    void aMissedDayResetsTheStreak() {
        assertThat(StudyStreak.compute(Set.of(TODAY.minusDays(2)), TODAY).days()).isZero();
    }
}
