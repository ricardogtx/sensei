package dev.sensei.learning;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class SpacedRepetitionTest {

    static final LocalDate TODAY = LocalDate.of(2026, 12, 16);

    @Test
    void intervalsGrowAndResetOnMiss() {
        VocabularyItem v = new VocabularyItem(null, "culprit", "culpado", TODAY);
        v.review(true, TODAY);
        assertThat(v.getIntervalDays()).isEqualTo(3);
        v.review(true, TODAY);
        assertThat(v.getIntervalDays()).isEqualTo(7);
        v.review(false, TODAY);
        assertThat(v.getIntervalDays()).isEqualTo(1);
        assertThat(v.getNextReview()).isEqualTo(TODAY.plusDays(1));
    }

    @Test
    void weakPointIsMasteredOnlyAfterTwoRightFreeProductionsInARow() {
        WeakPoint w = new WeakPoint(null, "ask sb", "", 1);
        w.record(true);
        assertThat(w.getStatus()).isEqualTo(WeakPoint.Status.ACTIVE);
        w.record(false);
        w.record(true);
        assertThat(w.getStatus()).isEqualTo(WeakPoint.Status.ACTIVE);
        w.record(true);
        assertThat(w.getStatus()).isEqualTo(WeakPoint.Status.MASTERED);
    }
}
