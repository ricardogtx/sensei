package dev.sensei.claude;

import dev.sensei.audit.AuditEvent.Decision;
import dev.sensei.audit.AuditEvent.Kind;
import dev.sensei.audit.AuditLog;
import dev.sensei.config.SenseiProperties;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Runs one Claude Code turn over the stream-json protocol and answers its permission requests.
 * Only the final structured output is returned; intermediate text is never shown to the learner
 * without passing through validation and sanitising.
 *
 * @author ricardogtx
 */
@Component
public class ClaudeRunner {

    private static final Logger log = LoggerFactory.getLogger(ClaudeRunner.class);

    private final ClaudeCommand command;
    private final PermissionPolicy policy;
    private final PermissionGate gate;
    private final AuditLog audit;
    private final JsonMapper json;
    private final SenseiProperties properties;

    public ClaudeRunner(ClaudeCommand command, PermissionPolicy policy, PermissionGate gate, AuditLog audit,
                        JsonMapper json, SenseiProperties properties) {
        this.command = command;
        this.policy = policy;
        this.gate = gate;
        this.audit = audit;
        this.json = json;
        this.properties = properties;
    }

    public static String newSessionId() {
        return UUID.randomUUID().toString();
    }

    public TeacherReply teacher(TeacherTurn turn) {
        return teacher(turn, TeacherListener.NONE);
    }

    public TeacherReply teacher(TeacherTurn turn, TeacherListener listener) {
        audit.record(turn.lessonId(), Kind.SESSION_START, null,
                (turn.resume() ? "resume " : "start ") + properties.mode() + " session", null);
        JsonNode output = run(command.teacher(turn), command.workingDirectory(), turn.prompt(), turn.lessonId(),
                this::teacherPermission, listener);
        return new TeacherReply(turn.sessionId(), output);
    }

    /** One offline turn of the teacher (no tools, no session): used for the optional IDE exercises. */
    public JsonNode offline(String prompt, String schema, TeacherListener listener) {
        audit.record(null, Kind.SESSION_START, null, "offline session (practice)", null);
        return run(command.offline(schema), command.workingDirectory(), prompt, null, (req) -> {
            String tool = req.path("tool_name").asString("");
            audit.record(null, Kind.TOOL_DECISION, tool, "offline session has no tools", Decision.BLOCKED);
            return false;
        }, listener);
    }

    /** Quarantined lookup: the only tool is WebFetch on allow-listed dictionary domains. */
    public JsonNode lookup(Long lessonId, String prompt, String schema) {
        return run(command.lookup(schema), command.workingDirectory(), prompt, lessonId, (req) -> {
            String tool = req.path("tool_name").asString("");
            String url = req.path("input").path("url").asString("");
            boolean allowed = "WebFetch".equals(tool) && isAllowedDictionaryUrl(url);
            audit.record(lessonId, Kind.LOOKUP, tool, url, allowed ? Decision.ALLOWED : Decision.BLOCKED);
            return allowed;
        }, TeacherListener.NONE);
    }

    boolean isAllowedDictionaryUrl(String url) {
        try {
            var uri = java.net.URI.create(url);
            return "https".equals(uri.getScheme()) && uri.getHost() != null
                    && properties.claude().dictionaryDomains().contains(uri.getHost().toLowerCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private boolean teacherPermission(JsonNode request) {
        Long lessonId = request.path("_lessonId").isNumber() ? request.path("_lessonId").asLong() : null;
        String tool = request.path("tool_name").asString("");
        JsonNode input = request.path("input");
        PermissionPolicy.Decision d = policy.decide(tool, input);
        String summary = summarize(tool, input);
        switch (d.outcome()) {
            case BLOCK -> {
                audit.record(lessonId, Kind.TOOL_DECISION, tool, summary + " — " + d.reason(), Decision.BLOCKED);
                return false;
            }
            case ALLOW -> {
                audit.record(lessonId, Kind.TOOL_DECISION, tool, summary, Decision.ALLOWED);
                return true;
            }
            default -> {
                audit.record(lessonId, Kind.TOOL_REQUEST, tool, summary, null);
                boolean ok = gate.await(lessonId, tool, summary);
                audit.record(lessonId, Kind.TOOL_DECISION, tool, summary,
                        ok ? Decision.APPROVED_BY_USER : Decision.REJECTED_BY_USER);
                return ok;
            }
        }
    }

    private static String summarize(String tool, JsonNode input) {
        if ("Bash".equals(tool)) {
            return input.path("command").asString("");
        }
        for (String f : List.of("file_path", "path", "notebook_path", "pattern", "url")) {
            if (input.has(f)) {
                return f + ": " + input.path(f).asString("");
            }
        }
        return input.toString();
    }

    private JsonNode run(List<String> cmd, Path cwd, String prompt, Long lessonId, Function<JsonNode, Boolean> permission,
                         TeacherListener listener) {
        ProcessBuilder pb = new ProcessBuilder(cmd).directory(cwd.toFile());
        pb.redirectErrorStream(false);
        pb.redirectError(ProcessBuilder.Redirect.DISCARD);
        // Never hand our own secrets to the child process.
        Map<String, String> env = pb.environment();
        env.keySet().removeIf(k -> k.startsWith("SENSEI_") || k.startsWith("SPRING_"));
        Process process;
        try {
            process = pb.start();
        } catch (IOException e) {
            throw new TeacherException("Cannot start Claude Code (" + cmd.get(0) + "). Is it installed and logged in?", e);
        }
        Thread watchdog = Thread.ofVirtual().start(() -> {
            try {
                if (!process.waitFor(properties.claude().timeoutSeconds(), TimeUnit.SECONDS)) {
                    log.warn("Teacher turn timed out after {}s; killing the process", properties.claude().timeoutSeconds());
                    process.destroyForcibly();
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
        try (BufferedWriter in = new BufferedWriter(new OutputStreamWriter(process.getOutputStream(), StandardCharsets.UTF_8));
             BufferedReader out = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
            send(in, Map.of("type", "control_request", "request_id", "init",
                    "request", Map.of("subtype", "initialize")));
            send(in, Map.of("type", "user", "message", Map.of("role", "user", "content", prompt)));

            String line;
            StringBuilder partial = new StringBuilder();
            while ((line = out.readLine()) != null) {
                JsonNode msg;
                try {
                    msg = json.readTree(line);
                } catch (RuntimeException e) {
                    continue;
                }
                String type = msg.path("type").asString("");
                if ("stream_event".equals(type)) {
                    onStreamEvent(msg.path("event"), partial, listener);
                } else if ("control_request".equals(type)) {
                    handleControl(in, msg, lessonId, permission);
                } else if ("result".equals(type)) {
                    return finish(msg, lessonId);
                }
            }
            throw new TeacherException("Claude Code ended without a result");
        } catch (IOException e) {
            throw new TeacherException("Lost connection with Claude Code", e);
        } finally {
            process.destroy();
            watchdog.interrupt();
        }
    }

    /** Forwards progress of the StructuredOutput tool call; anything else in the stream is ignored. */
    static void onStreamEvent(JsonNode event, StringBuilder partial, TeacherListener listener) {
        try {
            switch (event.path("type").asString("")) {
                case "content_block_start" -> {
                    JsonNode block = event.path("content_block");
                    if ("thinking".equals(block.path("type").asString(""))) {
                        listener.onThinking();
                    } else if ("tool_use".equals(block.path("type").asString(""))) {
                        partial.setLength(0);
                    }
                }
                case "content_block_delta" -> {
                    JsonNode delta = event.path("delta");
                    if ("input_json_delta".equals(delta.path("type").asString(""))) {
                        partial.append(delta.path("partial_json").asString(""));
                        listener.onOutput(partial.toString());
                    }
                }
                default -> { }
            }
        } catch (RuntimeException e) {
            // Progress is cosmetic: never let it break the turn.
            log.debug("Ignoring progress update: {}", e.getMessage());
        }
    }

    private void handleControl(BufferedWriter in, JsonNode msg, Long lessonId, Function<JsonNode, Boolean> permission)
            throws IOException {
        String requestId = msg.path("request_id").asString("");
        JsonNode request = msg.path("request");
        Map<String, Object> response = new LinkedHashMap<>();
        if ("can_use_tool".equals(request.path("subtype").asString(""))) {
            var withLesson = ((tools.jackson.databind.node.ObjectNode) request.deepCopy());
            if (lessonId != null) {
                withLesson.put("_lessonId", lessonId);
            }
            boolean allow = permission.apply(withLesson);
            if (allow) {
                response.put("behavior", "allow");
                response.put("updatedInput", request.path("input"));
            } else {
                response.put("behavior", "deny");
                response.put("message", "Not allowed by sensei's security policy. Continue without this tool.");
            }
        } else {
            // Any other control request (hooks, MCP, elicitation…) is refused.
            response.put("behavior", "deny");
        }
        send(in, Map.of("type", "control_response",
                "response", Map.of("subtype", "success", "request_id", requestId, "response", response)));
    }

    private JsonNode finish(JsonNode result, Long lessonId) {
        if (result.path("is_error").asBoolean(false) || !"success".equals(result.path("subtype").asString(""))) {
            audit.record(lessonId, Kind.ERROR, null, "Claude Code returned " + result.path("subtype").asString(""), null);
            throw new TeacherException("The teacher could not finish (" + result.path("subtype").asString("error") + ")");
        }
        JsonNode structured = result.get("structured_output");
        if (structured == null || !structured.isObject()) {
            audit.record(lessonId, Kind.OUTPUT_REJECTED, null, "missing structured output", null);
            throw new TeacherException("The teacher's answer did not follow the expected format");
        }
        return structured;
    }

    private void send(BufferedWriter in, Object message) throws IOException {
        in.write(json.writeValueAsString(message));
        in.write('\n');
        in.flush();
    }
}
