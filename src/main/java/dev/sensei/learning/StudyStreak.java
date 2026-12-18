package dev.sensei.learning;

import dev.sensei.course.Course;
import java.time.Clock;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Daily goal (at least one study action per day) and the streak of consecutive days.
 * Today without activity yet does not break the streak: it only ends after a full day is missed.
 *
 * @author ricardogtx
 */
@Service
public class StudyStreak {

    public record Status(int days, boolean doneToday, List<Boolean> lastWeek) {
    }

    private final ActivityRepository activities;
    private final Clock clock;

    public StudyStreak(ActivityRepository activities, Clock clock) {
        this.activities = activities;
        this.clock = clock;
    }

    @Transactional
    public void record(Course course, Activity.Kind kind) {
        activities.save(new Activity(course, LocalDate.now(clock), kind));
    }

    @Transactional(readOnly = true)
    public Status status() {
        LocalDate today = LocalDate.now(clock);
        Set<LocalDate> days = new HashSet<>(activities.daysSince(today.minusDays(400)));
        return compute(days, today);
    }

    static Status compute(Set<LocalDate> days, LocalDate today) {
        boolean doneToday = days.contains(today);
        LocalDate d = doneToday ? today : today.minusDays(1);
        int streak = 0;
        while (days.contains(d)) {
            streak++;
            d = d.minusDays(1);
        }
        List<Boolean> week = new java.util.ArrayList<>();
        for (int i = 6; i >= 0; i--) {
            week.add(days.contains(today.minusDays(i)));
        }
        return new Status(streak, doneToday, week);
    }
}
