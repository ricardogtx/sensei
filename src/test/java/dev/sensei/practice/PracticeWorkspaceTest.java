package dev.sensei.practice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.sensei.practice.PracticeWorkspace.Draft;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PracticeWorkspaceTest {

    static final String MAIN = """
            package practice;

            import java.sql.Connection;
            import java.sql.SQLException;

            public class StatusReserva {
                /** TODO: use PreparedStatement. */
                public String buscar(Connection c, String codigo) throws SQLException {
                    throw new UnsupportedOperationException("TODO");
                }
            }
            """;
    static final String TEST = """
            package practice;

            import static org.assertj.core.api.Assertions.assertThat;
            import java.sql.DriverManager;
            import org.junit.jupiter.api.Test;

            class StatusReservaTest {
                @Test
                void findsStatus() throws Exception {
                    try (var c = DriverManager.getConnection("jdbc:h2:mem:t")) {
                        assertThat(new StatusReserva().buscar(c, "X")).isNull();
                    }
                }
            }
            """;

    static Draft draft(String main, String test) {
        return new Draft("PreparedStatement contra SQL injection", "StatusReserva",
                "# Exercício\nImplemente o método usando PreparedStatement.", main, test);
    }

    @Test
    void folderNameIsNumberedAsciiSlug() {
        assertThat(PracticeWorkspace.folderName(3, "PreparedStatement contra injeção!"))
                .isEqualTo("03-preparedstatement-contra-injecao");
        assertThat(PracticeWorkspace.folderName(1, "!!!")).isEqualTo("01-exercicio");
    }

    @Test
    void acceptsAPlainExercise() {
        assertThat(PracticeWorkspace.problems(draft(MAIN, TEST))).isEmpty();
    }

    @Test
    void rejectsDangerousCode() {
        assertThat(PracticeWorkspace.problems(draft(MAIN.replace("import java.sql.SQLException;",
                "import java.io.File;\nimport java.sql.SQLException;"), TEST))).get().asString().contains("import");
        assertThat(PracticeWorkspace.problems(draft(MAIN.replace("throw new", "Runtime.getRuntime(); throw new"), TEST)))
                .isPresent();
        assertThat(PracticeWorkspace.problems(draft(MAIN, TEST.replace("jdbc:h2:mem:t", "jdbc:postgresql://x/db"))))
                .isPresent();
        assertThat(PracticeWorkspace.problems(draft(MAIN, TEST.replace("jdbc:h2:mem:t", "jdbc:h2:mem:t;INIT=RUNSCRIPT FROM 'x'"))))
                .isPresent();
        assertThat(PracticeWorkspace.problems(draft(MAIN.replace("TODO: use", "\\u0052untime"), TEST))).isPresent();
        assertThat(PracticeWorkspace.problems(draft(MAIN.replace("package practice;", "package other;"), TEST))).isPresent();
        assertThat(PracticeWorkspace.problems(new Draft("t", "bad name", "readme readme", MAIN, TEST))).isPresent();
    }

    @Test
    void writesTheProjectOnceAndReadsTheReport(@TempDir Path dir) throws Exception {
        Path ex = PracticeWorkspace.write(dir, "01-prepared", draft(MAIN, TEST));
        assertThat(ex.resolve("pom.xml")).content().contains("<artifactId>01-prepared</artifactId>");
        assertThat(ex.resolve("src/main/java/practice/StatusReserva.java")).exists();
        assertThat(ex.resolve("src/test/java/practice/StatusReservaTest.java")).exists();
        assertThatThrownBy(() -> PracticeWorkspace.write(dir, "01-prepared", draft(MAIN, TEST)))
                .isInstanceOf(IllegalStateException.class);

        assertThat(PracticeWorkspace.report(dir, "01-prepared", "StatusReserva")).isEmpty();
        Path reports = Files.createDirectories(ex.resolve("target/surefire-reports"));
        Files.writeString(reports.resolve("TEST-practice.StatusReservaTest.xml"),
                "<?xml version=\"1.0\"?><testsuite name=\"practice.StatusReservaTest\" tests=\"4\" failures=\"1\" "
                        + "errors=\"0\" skipped=\"0\"></testsuite>");
        assertThat(PracticeWorkspace.report(dir, "01-prepared", "StatusReserva"))
                .contains(new PracticeWorkspace.TestResult(4, 1));
        assertThat(PracticeWorkspace.solution(dir, "01-prepared", "StatusReserva")).get().asString()
                .contains("class StatusReserva");
    }

    @Test
    void reportWithDoctypeIsIgnored(@TempDir Path dir) throws Exception {
        Path ex = PracticeWorkspace.write(dir, "02-x", draft(MAIN, TEST));
        Path reports = Files.createDirectories(ex.resolve("target/surefire-reports"));
        Files.writeString(reports.resolve("TEST-practice.StatusReservaTest.xml"),
                "<?xml version=\"1.0\"?><!DOCTYPE t [<!ENTITY x SYSTEM \"file:///etc/passwd\">]>"
                        + "<testsuite tests=\"1\" failures=\"0\">&x;</testsuite>");
        assertThat(PracticeWorkspace.report(dir, "02-x", "StatusReserva")).isEmpty();
    }

    @Test
    void foldersCannotEscapeThePracticeDirectory(@TempDir Path dir) {
        assertThatThrownBy(() -> PracticeWorkspace.write(dir, "../01-x", draft(MAIN, TEST)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> PracticeWorkspace.solution(dir, "01-x/../../etc", "StatusReserva"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
