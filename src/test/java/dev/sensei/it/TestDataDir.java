package dev.sensei.it;

import dev.sensei.config.DataDirectory;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

final class TestDataDir {
    private TestDataDir() {
    }

    static Path create() {
        try {
            Path dir = Files.createTempDirectory("sensei-test-");
            DataDirectory.prepare(dir);
            return dir;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
