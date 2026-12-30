package dev.sensei.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DataDirectoryTest {

    @Test
    void refusesADataDirectoryInsideAGitRepository(@TempDir Path tmp) throws Exception {
        Files.createDirectory(tmp.resolve(".git"));
        assertThatThrownBy(() -> DataDirectory.prepare(tmp.resolve("data")))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("git repository");
    }

    @Test
    void createsOwnerOnlyDirectory(@TempDir Path tmp) throws Exception {
        Path dir = tmp.resolve("data");
        DataDirectory.prepare(dir);
        assertThat(Files.isDirectory(dir)).isTrue();
        assertThat(Files.getPosixFilePermissions(dir).toString()).doesNotContain("GROUP", "OTHERS");
    }

    @Test
    void startupGuardRefusesNonLoopback() {
        SenseiProperties full = new SenseiProperties(Path.of("/tmp"), SenseiProperties.Mode.FULL, Locale.ENGLISH, true,
                null, Map.of(), Map.of());
        assertThatThrownBy(() -> StartupGuards.verify(full, "0.0.0.0")).isInstanceOf(IllegalStateException.class);
        SenseiProperties restricted = new SenseiProperties(Path.of("/tmp"), SenseiProperties.Mode.RESTRICTED,
                Locale.ENGLISH, false, null, Map.of(), Map.of());
        assertThatThrownBy(() -> StartupGuards.verify(restricted, "")).isInstanceOf(IllegalStateException.class);
        StartupGuards.verify(restricted, "127.0.0.1");
    }
}
