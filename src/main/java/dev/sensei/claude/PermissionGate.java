package dev.sensei.claude;

import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.springframework.stereotype.Component;

/**
 * Pending tool approvals waiting for a click in the UI. A request that nobody answers is denied
 * after the timeout, so a forgotten tab never leaves a door open.
 *
 * @author ricardogtx
 */
@Component
public class PermissionGate {

    public record Pending(String id, Long lessonId, String toolName, String summary, Instant createdAt) {
    }

    private record Entry(Pending pending, CompletableFuture<Boolean> answer) {
    }

    private final Duration timeout;
    private final Map<String, Entry> pending = new ConcurrentHashMap<>();

    public PermissionGate(dev.sensei.config.SenseiProperties properties) {
        this.timeout = Duration.ofSeconds(properties.claude().approvalTimeoutSeconds());
    }

    /** Blocks the calling (process reader) thread until the learner answers or the timeout expires. */
    public boolean await(Long lessonId, String toolName, String summary) {
        String id = UUID.randomUUID().toString();
        Entry entry = new Entry(new Pending(id, lessonId, toolName, summary, Instant.now()), new CompletableFuture<>());
        pending.put(id, entry);
        try {
            return entry.answer().get(timeout.toSeconds(), TimeUnit.SECONDS);
        } catch (TimeoutException | ExecutionException e) {
            return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        } finally {
            pending.remove(id);
        }
    }

    public boolean answer(String id, boolean allow) {
        Entry entry = pending.get(id);
        if (entry == null) {
            return false;
        }
        return entry.answer().complete(allow);
    }

    public List<Pending> pendingFor(Long lessonId) {
        return pending.values().stream().map(Entry::pending)
                .filter(p -> p.lessonId() != null && p.lessonId().equals(lessonId)).toList();
    }

    public Collection<Pending> all() {
        return pending.values().stream().map(Entry::pending).toList();
    }
}
