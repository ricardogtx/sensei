package dev.sensei.claude;

import dev.sensei.config.SenseiProperties;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

/**
 * Decides what happens when the teacher asks to use a tool (FULL mode). Three outcomes:
 * <ul>
 *   <li>{@code BLOCK}: never allowed, not even with a click (exfiltration, secrets, destruction);</li>
 *   <li>{@code ALLOW}: file tools inside the configured free paths (e.g. the study folder);</li>
 *   <li>{@code ASK}: everything else waits for the learner's explicit approval in the UI.</li>
 * </ul>
 * This is the second line of defence; the first is the deny list handed to Claude Code itself
 * ({@link #claudeDenyRules}), which also covers what Claude Code would otherwise auto-approve.
 *
 * @author ricardogtx
 */
@Component
public class PermissionPolicy {

    public enum Outcome { ALLOW, ASK, BLOCK }

    public record Decision(Outcome outcome, String reason) {
    }

    /** Network / exfiltration tools, privilege escalation and destructive commands. */
    private static final Pattern BLOCKED_COMMAND = Pattern.compile(
            "(?i)(^|[\\s;&|(`$]|\\b)(curl|wget|nc|ncat|netcat|socat|telnet|ssh|scp|sftp|rsync|ftp|"
                    + "sudo|su|doas|pkexec|dd|mkfs(\\.\\w+)?|shred|crontab|at|"
                    + "nmap|tcpdump)(\\s|$|;|&|\\|)"
                    + "|git\\s+(push|remote\\s+add|send-email)"
                    + "|rm\\s+(-[a-z]*r[a-z]*f|-[a-z]*f[a-z]*r)"
                    + "|docker\\s+(rm|rmi|volume\\s+rm|system\\s+prune|run)"
                    + "|/dev/tcp/|/dev/udp/"
                    + "|urllib|requests\\.(get|post)|http\\.client|socket\\.|fetch\\(|XMLHttpRequest|Invoke-WebRequest"
                    + "|base64\\s+(-d|--decode)\\s*\\|\\s*(ba)?sh|\\|\\s*(ba)?sh(\\s|$)|eval\\s");

    /** Paths whose content must never reach the model. */
    private static final List<String> SECRET_PATH_MARKERS = List.of(
            "/.ssh", "/.gnupg", "/.aws", "/.kube", "/.docker", "/.config/gh", "/.m2/settings.xml",
            "/.claude/.credentials", "/.netrc", "/.pgpass", "/.git-credentials", "/infra-local",
            ".env", "access-token", "sensei.properties", "id_rsa", "id_ed25519", ".pem", ".p12", ".jks",
            ".keystore", "/etc/shadow", "/proc/");

    private static final Set<String> FILE_TOOLS = Set.of("Read", "Edit", "Write", "MultiEdit", "Glob", "Grep",
            "NotebookEdit", "NotebookRead");
    private static final Set<String> NEVER_TOOLS = Set.of("WebFetch", "WebSearch");

    private final List<Path> freePaths;
    private final Path dataDir;

    public PermissionPolicy(SenseiProperties properties) {
        this.dataDir = properties.dataDir();
        List<Path> paths = new ArrayList<>();
        for (Path p : properties.claude().freePaths()) {
            paths.add(p.toAbsolutePath().normalize());
        }
        this.freePaths = List.copyOf(paths);
    }

    public Decision decide(String toolName, JsonNode input) {
        if (toolName == null) {
            return new Decision(Outcome.BLOCK, "unknown tool");
        }
        if (NEVER_TOOLS.contains(toolName) || toolName.startsWith("mcp__")) {
            return new Decision(Outcome.BLOCK, "network tools are disabled for the teacher (quarantine rule)");
        }
        String text = input == null ? "" : input.toString();
        String secret = mentionsSecret(text);
        if (secret != null) {
            return new Decision(Outcome.BLOCK, "touches a protected path (" + secret + ")");
        }
        if ("Bash".equals(toolName)) {
            String command = input == null || input.get("command") == null ? "" : input.get("command").asString();
            if (BLOCKED_COMMAND.matcher(command).find()) {
                return new Decision(Outcome.BLOCK, "command is on the block list (network, privileges or destructive)");
            }
            return new Decision(Outcome.ASK, "shell commands always need your approval");
        }
        if (FILE_TOOLS.contains(toolName)) {
            Path target = targetPath(input);
            if (target != null && isInsideFreePath(target)) {
                return new Decision(Outcome.ALLOW, "inside a free path");
            }
            return new Decision(Outcome.ASK, "outside the free paths");
        }
        return new Decision(Outcome.ASK, "tool needs your approval");
    }

    String mentionsSecret(String text) {
        String lower = text.toLowerCase(Locale.ROOT);
        for (String marker : SECRET_PATH_MARKERS) {
            if (lower.contains(marker.toLowerCase(Locale.ROOT))) {
                return marker;
            }
        }
        if (lower.contains(dataDir.toString().toLowerCase(Locale.ROOT))) {
            return "sensei data directory";
        }
        return null;
    }

    private static Path targetPath(JsonNode input) {
        if (input == null) {
            return null;
        }
        for (String field : List.of("file_path", "path", "notebook_path")) {
            JsonNode v = input.get(field);
            if (v != null && v.isString() && !v.asString().isBlank()) {
                return Path.of(v.asString()).toAbsolutePath().normalize();
            }
        }
        return null;
    }

    private boolean isInsideFreePath(Path target) {
        for (Path free : freePaths) {
            if (target.startsWith(free)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Deny rules handed to Claude Code via {@code --settings}. Deny always wins in Claude Code,
     * including over its own auto-approval of read-only commands.
     */
    public List<String> claudeDenyRules() {
        List<String> rules = new ArrayList<>(List.of("WebFetch", "WebSearch"));
        for (String cmd : List.of("curl", "wget", "nc", "ncat", "netcat", "socat", "telnet", "ssh", "scp", "sftp",
                "rsync", "ftp", "sudo", "su", "doas", "pkexec", "dd", "mkfs", "shred", "crontab", "nmap", "tcpdump",
                "git push", "git remote add", "rm -rf", "rm -fr", "docker rm", "docker rmi", "docker volume rm",
                "docker system prune", "docker run")) {
            rules.add("Bash(" + cmd + ":*)");
        }
        for (String glob : List.of("~/.ssh/**", "~/.gnupg/**", "~/.aws/**", "~/.kube/**", "~/.docker/**",
                "~/.config/gh/**", "~/.m2/settings.xml", "~/.claude/.credentials.json", "~/.netrc", "~/.pgpass",
                "~/.git-credentials", "~/infra-local/**", "**/.env", "**/.env.*", "**/*.pem", "**/*.p12",
                "**/*.jks", "**/id_rsa*", "**/id_ed25519*", "/etc/shadow",
                dataDir + "/**")) {
            for (String tool : List.of("Read", "Edit", "Write")) {
                rules.add(tool + "(" + glob + ")");
            }
        }
        return rules;
    }
}
