package dev.sensei.claude;

import dev.sensei.config.SenseiProperties;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.springframework.stereotype.Component;

/**
 * Teacher instructions. Generic templates ship in the repository ({@code classpath:teachers/});
 * a personal version can override them from {@code <data-dir>/teachers/<name>.md} without ever
 * touching the repository.
 *
 * @author ricardogtx
 */
@Component
public class TeacherTemplates {

    private final Path overrides;

    public TeacherTemplates(SenseiProperties properties) {
        this.overrides = properties.dataDir().resolve("teachers");
    }

    public String load(String name) {
        if (!name.matches("[a-z0-9-]{1,60}")) {
            throw new IllegalArgumentException("Invalid teacher template name");
        }
        Path personal = overrides.resolve(name + ".md");
        try {
            if (Files.isRegularFile(personal)) {
                return Files.readString(personal, StandardCharsets.UTF_8);
            }
            try (InputStream in = getClass().getResourceAsStream("/teachers/" + name + ".md")) {
                if (in == null) {
                    throw new IllegalStateException("No teacher template named " + name);
                }
                return new String(in.readAllBytes(), StandardCharsets.UTF_8);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public String schema(String name) {
        try (InputStream in = getClass().getResourceAsStream("/schemas/" + name + ".json")) {
            if (in == null) {
                throw new IllegalStateException("No schema named " + name);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).replaceAll("\\s+", " ");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
