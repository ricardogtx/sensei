package dev.sensei.course;

import dev.sensei.config.SenseiProperties;
import dev.sensei.config.SenseiProperties.CourseSettings;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Creates (or updates) the courses declared in {@code sensei.courses.*} at startup, so personal courses
 * live only in the private configuration, never in the repository.
 *
 * @author ricardogtx
 */
@Component
public class CourseBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(CourseBootstrap.class);

    private final SenseiProperties properties;
    private final CourseRepository courses;

    public CourseBootstrap(SenseiProperties properties, CourseRepository courses) {
        this.properties = properties;
        this.courses = courses;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        for (Map.Entry<String, CourseSettings> e : properties.coursesOrEmpty().entrySet()) {
            String slug = e.getKey();
            CourseSettings s = e.getValue();
            if (!slug.matches("[a-z0-9-]{1,60}") || s.name() == null || s.name().isBlank()
                    || !s.teacher().matches("[a-z0-9-]{1,60}")) {
                throw new IllegalStateException("Invalid course declaration: sensei.courses." + slug);
            }
            Course course = courses.findBySlug(slug).orElse(null);
            if (course == null) {
                courses.save(new Course(slug, s.name(), s.description(), s.teacher(), s.position()));
                log.info("Course {} created from configuration", slug);
            } else {
                course.update(s.name(), s.description(), s.teacher(), s.position());
            }
        }
    }
}
