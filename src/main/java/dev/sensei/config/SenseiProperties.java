package dev.sensei.config;

import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * All sensei settings ({@code sensei.*}). Personal values go in
 * {@code <data-dir>/sensei.properties}, never in the repository.
 *
 * @param dataDir    personal data directory (set from SENSEI_DATA_DIR at startup)
 * @param mode       how much power the teacher (Claude Code) gets
 * @param locale     UI language
 * @param allowRemote must stay false: v1 only listens on loopback
 * @param claude     Claude Code process settings
 * @param exports    course slug → Markdown file where progress is exported after each lesson
 * @author ricardogtx
 */
@ConfigurationProperties(prefix = "sensei")
public record SenseiProperties(
        Path dataDir,
        @DefaultValue("RESTRICTED") Mode mode,
        @DefaultValue("en") Locale locale,
        @DefaultValue("false") boolean allowRemote,
        @DefaultValue Claude claude,
        Map<String, Path> exports) {

    public Map<String, Path> exportsOrEmpty() {
        return exports == null ? Map.of() : exports;
    }

    public enum Mode {
        /** No shell, no file tools; the backend sends all context. Safe default. */
        RESTRICTED,
        /** Same tools as an interactive Claude Code session, behind approvals and deny rules. */
        FULL
    }

    /**
     * @param command           executable name or absolute path of Claude Code
     * @param model             optional model alias (empty = Claude Code default)
     * @param workingDirectory  FULL mode only: where Claude runs (its memory/CLAUDE.md are tied to it)
     * @param timeoutSeconds    hard limit per teacher turn
     * @param dictionaryDomains the only domains the quarantined lookup agent may fetch
     * @param freePaths         FULL mode: file tools inside these paths need no approval
     * @param requireSandbox    FULL mode: without Claude Code's OS sandbox the shell tool is removed
     * @param approvalTimeoutSeconds unanswered tool approvals are denied after this time
     */
    public record Claude(
            @DefaultValue("claude") String command,
            @DefaultValue("") String model,
            Path workingDirectory,
            @DefaultValue("300") int timeoutSeconds,
            @DefaultValue({"dictionary.cambridge.org", "www.oxfordlearnersdictionaries.com",
                    "www.merriam-webster.com"}) List<String> dictionaryDomains,
            @DefaultValue({}) List<Path> freePaths,
            @DefaultValue("true") boolean requireSandbox,
            @DefaultValue("600") int approvalTimeoutSeconds) {
    }
}
