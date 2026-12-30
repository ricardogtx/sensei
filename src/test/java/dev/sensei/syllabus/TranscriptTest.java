package dev.sensei.syllabus;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * @author ricardogtx
 */
class TranscriptTest {

    static final String SRT = """
            1
            00:00:00,000 --> 00:00:28,580
             Olá galera, beleza?

            2
            00:00:28,580 --> 00:00:46,480
             Hoje vamos ver RAG.

            3
            00:01:05,000 --> 00:01:10,000
             Agora o código.

            4
            01:02:03,000 --> 01:02:05,000
             Fim.
            """;

    @Test
    void dropsCueNumbersAndMarksAboutEveryMinute() {
        assertThat(Transcript.compact(SRT, 10_000)).isEqualTo(
                "[00:00] Olá galera, beleza? Hoje vamos ver RAG.\n\n[01:05] Agora o código.\n\n[1:02:03] Fim.");
    }

    @Test
    void truncatesLongTranscripts() {
        assertThat(Transcript.compact(SRT, 20)).endsWith("[…transcript truncated]").startsWith("[00:00] Olá galera,");
    }

    @Test
    void keepsPlainTextAsIs() {
        assertThat(Transcript.compact("line one\n\n42\nline two", 1000)).isEqualTo("line one 42 line two");
    }
}
