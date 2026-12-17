package dev.sensei.config;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Map;

/**
 * Where personal data lives: database (SQLite), access token, local config, exports.
 * <p>
 * Safety rule: the data directory must never sit inside a git working tree, so personal
 * data can never be committed by accident. Startup fails if it does.
 *
 * @author ricardogtx
 */
public final class DataDirectory {

    public static final String ENV_VAR = "SENSEI_DATA_DIR";

    private DataDirectory() {
    }

    public static Path resolve(Map<String, String> env) {
        String configured = env.get(ENV_VAR);
        Path dir = (configured == null || configured.isBlank())
                ? Path.of(System.getProperty("user.home"), ".sensei")
                : Path.of(configured);
        return dir.toAbsolutePath().normalize();
    }

    public static void prepare(Path dir) {
        Path gitRoot = findEnclosingGitRepository(dir);
        if (gitRoot != null) {
            throw new IllegalStateException("Refusing to start: data directory " + dir
                    + " is inside the git repository " + gitRoot
                    + ". Personal data must live outside any repository. Set " + ENV_VAR + " to another path.");
        }
        try {
            if (Files.notExists(dir)) {
                Files.createDirectories(dir);
            }
            restrictToOwner(dir, "rwx------");
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot prepare data directory " + dir, e);
        }
        System.setProperty("sensei.data-dir", dir.toString());
    }

    /** Returns the first ancestor (or the dir itself) that contains a .git entry, or null. */
    static Path findEnclosingGitRepository(Path dir) {
        for (Path p = dir.toAbsolutePath().normalize(); p != null; p = p.getParent()) {
            if (Files.exists(p.resolve(".git"))) {
                return p;
            }
        }
        return null;
    }

    public static void restrictToOwner(Path path, String perms) throws IOException {
        if (path.getFileSystem().supportedFileAttributeViews().contains("posix")) {
            Files.setPosixFilePermissions(path, PosixFilePermissions.fromString(perms));
        }
    }
}
