package dev.sensei.syllabus;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * @author ricardogtx
 */
class SyllabusTest {

    @TempDir
    Path dir;

    Syllabus parse(String... lines) {
        return Syllabus.parse(List.of(lines), dir);
    }

    void touch(String name) throws IOException {
        Files.createDirectories(dir.resolve(name).getParent());
        Files.writeString(dir.resolve(name), "1\n00:00:00,000 --> 00:00:02,000\nhello\n");
    }

    @Test
    void rejectsTranscriptsOutsideTheDirectory() {
        assertThatThrownBy(() -> parse("a\tg\tt\t10\t../secret.txt")).hasMessageContaining("outside");
        assertThatThrownBy(() -> parse("a\tg\tt\t10\t/etc/passwd")).hasMessageContaining("outside");
    }

    @Test
    void rejectsMalformedLines() {
        assertThatThrownBy(() -> parse("a\tg\tt\t10")).hasMessageContaining("5 tab-separated");
        assertThatThrownBy(() -> parse("a\tg\tt\tten\tx.srt")).hasMessageContaining("minutes");
        assertThatThrownBy(() -> parse("a\tg\tt\t1\tx.srt", "a\tg\tt\t1\ty.srt")).hasMessageContaining("repeated");
        assertThatThrownBy(() -> parse("a b\tg\tt\t1\tx.srt")).hasMessageContaining("invalid");
    }

    @Test
    void ignoresCommentsAndBlankLines() {
        assertThat(parse("# header", "", "a\tg\tt\t1\tx.srt").units()).hasSize(1);
    }

    @Test
    void mergesShortClassesOfTheSameGroup() throws IOException {
        for (String f : List.of("1.srt", "2.srt", "3.srt", "4.srt", "5.srt")) {
            touch(f);
        }
        Syllabus s = parse("1\tA\tc1\t30\t1.srt", "2\tA\tc2\t10\t2.srt", "3\tA\tc3\t8\t3.srt",
                "4\tA\tc4\t20\t4.srt", "5\tB\tc5\t5\t5.srt");
        assertThat(s.next(Set.of(), 15)).extracting(Syllabus.Unit::key).containsExactly("1");
        assertThat(s.next(Set.of("1"), 15)).extracting(Syllabus.Unit::key).containsExactly("2", "3");
        assertThat(s.next(Set.of("1", "2", "3"), 15)).extracting(Syllabus.Unit::key).containsExactly("4");
        // never crosses into another group
        assertThat(s.next(Set.of("1", "2", "3", "4"), 15)).extracting(Syllabus.Unit::key).containsExactly("5");
        assertThat(s.next(Set.of("1", "2", "3", "4", "5"), 15)).isEmpty();
    }

    @Test
    void stopsAtAClassNotTranscribedYet() throws IOException {
        touch("1.srt");
        Syllabus s = parse("1\tA\tc1\t5\t1.srt", "2\tA\tc2\t5\t2.srt");
        assertThat(s.next(Set.of(), 15)).extracting(Syllabus.Unit::key).containsExactly("1");
        List<Syllabus.Unit> next = s.next(Set.of("1"), 15);
        assertThat(next).extracting(Syllabus.Unit::key).containsExactly("2");
        assertThat(next.get(0).ready()).isFalse();
    }
}
