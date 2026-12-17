package dev.sensei.security;

import dev.sensei.config.DataDirectory;
import dev.sensei.config.SenseiProperties;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.util.Base64;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * The access token is the only credential. It is generated once (256 random bits), stored in
 * {@code <data-dir>/access-token} with owner-only permissions, and never logged or printed.
 *
 * @author ricardogtx
 */
@Component
public class AccessTokenStore {

    private static final Logger log = LoggerFactory.getLogger(AccessTokenStore.class);
    static final String FILE_NAME = "access-token";

    private final String token;

    public AccessTokenStore(SenseiProperties properties) {
        this.token = loadOrCreate(properties.dataDir().resolve(FILE_NAME));
    }

    public String token() {
        return token;
    }

    static String loadOrCreate(Path file) {
        try {
            if (Files.exists(file)) {
                String existing = Files.readString(file, StandardCharsets.UTF_8).strip();
                if (existing.length() >= 32) {
                    DataDirectory.restrictToOwner(file, "rw-------");
                    return existing;
                }
            }
            byte[] bytes = new byte[32];
            new SecureRandom().nextBytes(bytes);
            String created = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
            Files.writeString(file, created + System.lineSeparator(), StandardCharsets.UTF_8);
            DataDirectory.restrictToOwner(file, "rw-------");
            log.info("New access token created. Read it from {} (it is never printed).", file);
            return created;
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read or create the access token file", e);
        }
    }
}
