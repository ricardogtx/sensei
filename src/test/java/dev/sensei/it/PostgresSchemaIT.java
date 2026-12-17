package dev.sensei.it;

import static org.assertj.core.api.Assertions.assertThat;

import dev.sensei.course.CourseRepository;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** PostgreSQL migrations run and Hibernate validates the schema against the entities. */
@SpringBootTest
@Testcontainers(disabledWithoutDocker = true)
@ActiveProfiles("postgres")
class PostgresSchemaIT {

    static final Path DATA = TestDataDir.create();

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine");

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry r) {
        r.add("sensei.data-dir", DATA::toString);
        r.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        r.add("spring.datasource.username", POSTGRES::getUsername);
        r.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired
    CourseRepository courses;

    @Test
    void migrationsMatchTheEntities() {
        assertThat(courses.findBySlug("english")).isPresent();
    }
}
