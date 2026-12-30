package dev.sensei.claude;

import dev.sensei.config.SenseiProperties;
import dev.sensei.config.SenseiProperties.Mode;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * Builds the Claude Code command line for each mode. Every invocation:
 * <ul>
 *   <li>ignores the user's own settings files ({@code --setting-sources ""}), so a permissive
 *       personal setup (e.g. "allow everything" in the chat) never leaks into sensei;</li>
 *   <li>loads no MCP servers ({@code --strict-mcp-config});</li>
 *   <li>asks the backend before any tool use that is not auto-approved ({@code --permission-prompt-tool stdio});</li>
 *   <li>must answer with JSON matching a schema ({@code --json-schema}).</li>
 * </ul>
 *
 * @author ricardogtx
 */
@Component
public class ClaudeCommand {

    private static final Logger log = LoggerFactory.getLogger(ClaudeCommand.class);

    private final SenseiProperties properties;
    private final PermissionPolicy policy;
    private final JsonMapper json;
    private final boolean sandboxAvailable;

    public ClaudeCommand(SenseiProperties properties, PermissionPolicy policy, JsonMapper json) {
        this.properties = properties;
        this.policy = policy;
        this.json = json;
        this.sandboxAvailable = onPath("bwrap") && onPath("socat");
        if (properties.mode() == Mode.FULL && !sandboxAvailable && properties.claude().requireSandbox()) {
            log.warn("Claude Code sandbox unavailable (needs bubblewrap and socat): the shell tool is disabled in FULL mode.");
        }
    }

    public boolean shellEnabled() {
        return properties.mode() == Mode.FULL && (sandboxAvailable || !properties.claude().requireSandbox());
    }

    public boolean sandboxAvailable() {
        return sandboxAvailable;
    }

    /** Working directory of the teacher process. */
    public Path workingDirectory() {
        if (properties.mode() == Mode.FULL && properties.claude().workingDirectory() != null) {
            return properties.claude().workingDirectory();
        }
        Path ws = properties.dataDir().resolve("teacher-workspace");
        try {
            Files.createDirectories(ws);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return ws;
    }

    public List<String> teacher(TeacherTurn turn) {
        List<String> cmd = base(turn.schema());
        cmd.add("--include-partial-messages");
        if (turn.resume()) {
            cmd.addAll(List.of("--resume", turn.sessionId()));
        } else {
            cmd.addAll(List.of("--session-id", turn.sessionId()));
        }
        if (properties.mode() == Mode.FULL) {
            List<String> tools = new ArrayList<>(List.of("Read", "Edit", "Write", "Glob", "Grep"));
            if (shellEnabled()) {
                tools.add("Bash");
            }
            cmd.addAll(List.of("--tools", String.join(",", tools)));
            cmd.addAll(List.of("--settings", settingsJson(true)));
        } else {
            // No tools at all: the backend sends every piece of context in the prompt.
            cmd.addAll(List.of("--restricted", "--tools", ""));
            cmd.addAll(List.of("--settings", settingsJson(false)));
        }
        return cmd;
    }

    /** Offline teacher: no tools at all and no session kept, in any mode; everything comes in the prompt. */
    public List<String> offline(String schema) {
        List<String> cmd = base(schema);
        cmd.addAll(List.of("--restricted", "--tools", "", "--no-session-persistence"));
        cmd.addAll(List.of("--settings", settingsJson(false)));
        return cmd;
    }

    /** Quarantined dictionary agent: only WebFetch, only allow-listed domains, no memory, no data. */
    public List<String> lookup(String schema) {
        List<String> cmd = base(schema);
        cmd.addAll(List.of("--restricted", "--tools", "WebFetch", "--no-session-persistence"));
        List<String> allow = new ArrayList<>();
        for (String domain : properties.claude().dictionaryDomains()) {
            allow.add("WebFetch(domain:" + domain + ")");
        }
        Map<String, Object> settings = new LinkedHashMap<>();
        settings.put("permissions", Map.of("defaultMode", "dontAsk", "allow", allow, "deny", List.of("WebSearch", "Bash")));
        cmd.addAll(List.of("--settings", json.writeValueAsString(settings)));
        return cmd;
    }

    private List<String> base(String schema) {
        List<String> cmd = new ArrayList<>(List.of(properties.claude().command(), "-p",
                "--input-format", "stream-json", "--output-format", "stream-json", "--verbose",
                "--setting-sources", "", "--strict-mcp-config",
                "--permission-mode", "default", "--permission-prompt-tool", "stdio",
                "--json-schema", schema));
        if (!properties.claude().model().isBlank()) {
            cmd.addAll(List.of("--model", properties.claude().model()));
        }
        return cmd;
    }

    String settingsJson(boolean full) {
        Map<String, Object> permissions = new LinkedHashMap<>();
        permissions.put("defaultMode", "default");
        permissions.put("deny", policy.claudeDenyRules());
        Map<String, Object> settings = new LinkedHashMap<>();
        settings.put("permissions", permissions);
        if (full && shellEnabled() && sandboxAvailable) {
            settings.put("sandbox", Map.of("enabled", true, "autoAllowBashIfSandboxed", false,
                    "allowUnsandboxedCommands", false));
        }
        return json.writeValueAsString(settings);
    }

    private static boolean onPath(String program) {
        String path = System.getenv("PATH");
        if (path == null) {
            return false;
        }
        for (String dir : path.split(java.io.File.pathSeparator)) {
            if (Files.isExecutable(Path.of(dir, program))) {
                return true;
            }
        }
        return false;
    }
}
