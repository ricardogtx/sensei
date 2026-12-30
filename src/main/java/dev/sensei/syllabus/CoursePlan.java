package dev.sensei.syllabus;

import dev.sensei.config.SenseiProperties;
import dev.sensei.config.SenseiProperties.CourseSettings;
import dev.sensei.course.Course;
import dev.sensei.lesson.Lesson;
import dev.sensei.lesson.LessonRepository;
import dev.sensei.lesson.LessonStatus;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Courses that follow a syllabus of recorded classes: which classes the next lesson covers and whether
 * the learner is on pace to finish before the deadline.
 *
 * @author ricardogtx
 */
@Service
public class CoursePlan {

    private static final Logger log = LoggerFactory.getLogger(CoursePlan.class);

    /**
     * @param classesDone  classes covered by corrected lessons
     * @param minutesLeft  video minutes not covered yet
     * @param daysLeft     days until the deadline, today included (null without deadline)
     * @param minutesPerDay video minutes per day needed to finish on time (null without deadline)
     * @param next         what the next lesson covers (empty when finished)
     * @param nextReady    false while the next class is still being transcribed
     */
    public record Pace(int classesDone, int classesTotal, int minutesDone, int minutesTotal, int minutesLeft,
                       LocalDate deadline, Long daysLeft, Integer minutesPerDay, String next, boolean nextReady) {

        public int percent() {
            return minutesTotal == 0 ? 0 : (int) Math.round(minutesDone * 100.0 / minutesTotal);
        }
    }

    private record Cached(FileTime modified, Syllabus syllabus) {
    }

    private final SenseiProperties properties;
    private final LessonRepository lessons;
    private final Clock clock;
    private final Map<String, Cached> cache = new ConcurrentHashMap<>();

    public CoursePlan(SenseiProperties properties, LessonRepository lessons, Clock clock) {
        this.properties = properties;
        this.lessons = lessons;
        this.clock = clock;
    }

    public Optional<CourseSettings> settings(Course course) {
        return Optional.ofNullable(properties.coursesOrEmpty().get(course.getSlug()));
    }

    /** Rewrites allowed per question in this course; 0 means no limit. */
    public int maxRewrites(Course course) {
        return settings(course).map(CourseSettings::maxRewrites).filter(n -> n > 0).orElse(0);
    }

    /** Later lessons that may review a weak point before it is parked for IDE practice; 0 means no limit. */
    public int maxReviews(Course course) {
        return settings(course).map(CourseSettings::maxReviews).filter(n -> n > 0).orElse(0);
    }

    /** Folder of the optional IDE exercises, when the course has one. */
    public Optional<java.nio.file.Path> practiceDir(Course course) {
        return settings(course).map(CourseSettings::practiceDir);
    }

    /** Whether one more rewrite is allowed for a question that already has {@code attempts} answers. */
    public static boolean rewriteAllowed(int attempts, int maxRewrites) {
        return maxRewrites <= 0 || attempts - 1 < maxRewrites;
    }

    public Optional<Syllabus> syllabus(Course course) {
        return settings(course).map(CourseSettings::syllabus).flatMap(path -> load(course.getSlug(), path));
    }

    private Optional<Syllabus> load(String slug, Path path) {
        try {
            FileTime modified = Files.getLastModifiedTime(path);
            Cached c = cache.get(slug);
            if (c == null || !c.modified().equals(modified)) {
                c = new Cached(modified, Syllabus.load(path));
                cache.put(slug, c);
            }
            return Optional.of(c.syllabus());
        } catch (RuntimeException | java.io.IOException e) {
            log.warn("Syllabus of course {} unavailable: {}", slug, e.getMessage());
            return Optional.empty();
        }
    }

    /** Classes for the next lesson of the course (empty when the syllabus is finished). */
    public List<Syllabus.Unit> nextUnits(Course course) {
        return syllabus(course).map(s -> s.next(usedKeys(course), minMinutes(course))).orElse(List.of());
    }

    public Optional<Pace> pace(Course course) {
        Optional<Syllabus> syllabus = syllabus(course);
        if (syllabus.isEmpty()) {
            return Optional.empty();
        }
        Set<String> done = new HashSet<>();
        for (Lesson l : lessons.findByCourseIdOrderByNumberDesc(course.getId())) {
            if (l.getStatus() == LessonStatus.CORRECTED || l.getStatus() == LessonStatus.CLOSED) {
                done.addAll(l.getSourceKeys());
            }
        }
        LocalDate deadline = settings(course).map(CourseSettings::deadline).orElse(null);
        List<Syllabus.Unit> next = syllabus.get().next(usedKeys(course), minMinutes(course));
        return Optional.of(compute(syllabus.get(), done, deadline, LocalDate.now(clock), next));
    }

    static Pace compute(Syllabus syllabus, Set<String> done, LocalDate deadline, LocalDate today,
                        List<Syllabus.Unit> next) {
        int total = 0;
        int covered = 0;
        int classes = 0;
        for (Syllabus.Unit u : syllabus.units()) {
            total += u.minutes();
            if (done.contains(u.key())) {
                covered += u.minutes();
                classes++;
            }
        }
        int left = total - covered;
        Long days = null;
        Integer perDay = null;
        if (deadline != null) {
            days = Math.max(1, ChronoUnit.DAYS.between(today, deadline) + 1);
            perDay = (int) Math.ceil(left / (double) days);
        }
        String nextLabel = next.isEmpty() ? null : next.get(0).group() + " · "
                + String.join(" + ", next.stream().map(Syllabus.Unit::title).toList());
        boolean ready = !next.isEmpty() && next.stream().allMatch(Syllabus.Unit::ready);
        return new Pace(classes, syllabus.units().size(), covered, total, left, deadline, days, perDay, nextLabel, ready);
    }

    /** Human label of the classes a lesson replaced, e.g. for the lesson page. */
    public String label(Course course, List<String> keys) {
        if (keys.isEmpty()) {
            return null;
        }
        return syllabus(course).map(s -> {
            List<String> parts = keys.stream().map(s::byKey).filter(java.util.Objects::nonNull)
                    .map(u -> u.title() + " (" + u.minutes() + " min)").toList();
            Syllabus.Unit first = s.byKey(keys.get(0));
            return parts.isEmpty() ? null : (first == null ? "" : first.group() + " · ") + String.join(" + ", parts);
        }).orElse(null);
    }

    private Set<String> usedKeys(Course course) {
        Set<String> used = new HashSet<>();
        lessons.findByCourseIdOrderByNumberDesc(course.getId()).forEach(l -> used.addAll(l.getSourceKeys()));
        return used;
    }

    private int minMinutes(Course course) {
        return settings(course).map(CourseSettings::minMinutes).orElse(15);
    }
}
