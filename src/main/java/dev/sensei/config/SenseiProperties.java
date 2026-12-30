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
 * @param courses    extra courses declared by the learner (slug → settings), created at startup
 * @author ricardogtx
 */
@ConfigurationProperties(prefix = "sensei")
public record SenseiProperties(
        Path dataDir,
        @DefaultValue("RESTRICTED") Mode mode,
        @DefaultValue("en") Locale locale,
        @DefaultValue("false") boolean allowRemote,
        @DefaultValue Claude claude,
        Map<String, Path> exports,
        Map<String, CourseSettings> courses) {

    public Map<String, Path> exportsOrEmpty() {
        return exports == null ? Map.of() : exports;
    }

    public Map<String, CourseSettings> coursesOrEmpty() {
        return courses == null ? Map.of() : courses;
    }

    /**
     * A course declared in {@code sensei.properties}, e.g. a recorded course studied from its transcripts.
     *
     * @param name        display name
     * @param description short description
     * @param teacher     teacher template name ({@code teachers/<teacher>.md})
     * @param position    order on the dashboard
     * @param syllabus    optional TSV index of recorded classes (see {@code Syllabus}); one lesson per class
     * @param deadline    optional date to finish the syllabus; enables the pace indicator
     * @param minMinutes  classes shorter than this are merged with the next one of the same group
     * @param maxRewrites how many times a question that was not right can be rewritten (0 = no limit)
     * @param maxReviews  how many later lessons may review a weak point before it is parked for hands-on
     *                    practice in the IDE (0 = no limit)
     * @param practiceDir optional folder for the extra hands-on exercises solved in the IDE
     */
    public record CourseSettings(
            String name,
            @DefaultValue("") String description,
            @DefaultValue("video-course-teacher") String teacher,
            @DefaultValue("10") int position,
            Path syllabus,
            java.time.LocalDate deadline,
            @DefaultValue("15") int minMinutes,
            @DefaultValue("0") int maxRewrites,
            @DefaultValue("0") int maxReviews,
            Path practiceDir) {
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
