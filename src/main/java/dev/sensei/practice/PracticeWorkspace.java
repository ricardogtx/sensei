package dev.sensei.practice;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Element;

/**
 * Files of the hands-on exercises. The teacher only supplies the README and two Java sources; the
 * folder name, the layout and the {@code pom.xml} are fixed here. The sources are checked before
 * they touch the disk, because the learner will run them: one package, allow-listed imports only, and
 * nothing that reaches the file system, the network, processes or reflection.
 *
 * @author ricardogtx
 */
public final class PracticeWorkspace {

    public static final String PACKAGE = "practice";
    static final int MAX_SOURCE_CHARS = 16_000;
    static final int MAX_README_CHARS = 8_000;
    static final int MAX_SOLUTION_BYTES = 40_000;

    private static final Pattern CLASS_NAME = Pattern.compile("[A-Z][A-Za-z0-9]{1,40}");
    private static final Pattern IMPORT = Pattern.compile("^\\s*import\\s+(static\\s+)?([\\w.]+(\\.\\*)?)\\s*;", Pattern.MULTILINE);
    private static final List<String> ALLOWED_IMPORTS = List.of(
            PACKAGE + ".", "java.util.", "java.time.", "java.math.", "java.text.", "java.sql.",
            "jakarta.validation.", "org.hibernate.validator.", "org.junit.jupiter.", "org.assertj.", "org.h2.jdbcx.");
    /** Forbidden anywhere in the code, also as fully qualified names. */
    private static final List<Pattern> FORBIDDEN = List.of(
            Pattern.compile("\\bRuntime\\b"), Pattern.compile("\\bProcess(Builder|Handle)?\\b"),
            Pattern.compile("\\bjava\\s*\\.\\s*(io|nio|net|lang\\s*\\.\\s*reflect|lang\\s*\\.\\s*invoke)\\b"),
            Pattern.compile("\\bjavax\\s*\\.\\s*(script|naming|net|management)\\b"),
            Pattern.compile("\\b(System\\s*\\.\\s*(exit|getenv|setProperty|load|loadLibrary|setSecurityManager))\\b"),
            Pattern.compile("\\b(Class\\s*\\.\\s*forName|getDeclared\\w*|setAccessible|ClassLoader|MethodHandles?)\\b"),
            Pattern.compile("\\b(Thread|ExecutorService|Executors|ForkJoinPool|CompletableFuture|Timer)\\b"),
            Pattern.compile("\\b(Socket|ServerSocket|URL|URI|HttpClient|InetAddress|Files|Paths|File)\\b"),
            Pattern.compile("\\b(Unsafe|native|sun\\s*\\.|jdk\\s*\\.\\s*internal)\\b"),
            Pattern.compile("\\\\u[0-9a-fA-F]{4}"),
            Pattern.compile("jdbc:(?!h2:mem:)", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(INIT\\s*=|RUNSCRIPT|CREATE\\s+ALIAS|LINK_SCHEMA|FILE_READ|FILE_WRITE|CSVREAD|CSVWRITE)\\b",
                    Pattern.CASE_INSENSITIVE));

    /** What the teacher produced for one exercise. */
    public record Draft(String title, String className, String readmeMarkdown, String mainJava, String testJava) {
    }

    /** Totals of the Maven (surefire) report. */
    public record TestResult(int run, int failed) {
    }

    private PracticeWorkspace() {
    }

    /** {@code 03-preparedstatement-contra-injection}: number plus an ASCII slug of the title. */
    public static String folderName(int number, String title) {
        String ascii = Normalizer.normalize(title == null ? "" : title, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-").replaceAll("(^-+|-+$)", "");
        if (ascii.length() > 50) {
            ascii = ascii.substring(0, 50).replaceAll("-+$", "");
        }
        return String.format(Locale.ROOT, "%02d-%s", number, ascii.isEmpty() ? "exercicio" : ascii);
    }

    /** Rejects a draft that does not follow the rules; returns the reason, or empty when it is fine. */
    public static Optional<String> problems(Draft d) {
        if (d.className() == null || !CLASS_NAME.matcher(d.className()).matches()) {
            return Optional.of("invalid class name");
        }
        if (d.readmeMarkdown() == null || d.readmeMarkdown().length() > MAX_README_CHARS) {
            return Optional.of("README too long");
        }
        for (String[] src : new String[][] {{"main", d.mainJava(), d.className()},
                {"test", d.testJava(), d.className() + "Test"}}) {
            String code = src[1];
            if (code == null || code.isBlank() || code.length() > MAX_SOURCE_CHARS) {
                return Optional.of(src[0] + " source missing or too long");
            }
            if (!Pattern.compile("^\\s*package\\s+" + PACKAGE + "\\s*;", Pattern.MULTILINE).matcher(code).find()) {
                return Optional.of(src[0] + " source must be in package " + PACKAGE);
            }
            if (!Pattern.compile("\\b(class|record|enum|interface)\\s+" + src[2] + "\\b").matcher(code).find()) {
                return Optional.of(src[0] + " source must declare " + src[2]);
            }
            Matcher m = IMPORT.matcher(code);
            while (m.find()) {
                String imported = m.group(2);
                if (ALLOWED_IMPORTS.stream().noneMatch(imported::startsWith)) {
                    return Optional.of("import not allowed: " + imported);
                }
            }
            for (Pattern p : FORBIDDEN) {
                Matcher f = p.matcher(code);
                if (f.find()) {
                    return Optional.of("forbidden construct in " + src[0] + " source: " + f.group());
                }
            }
        }
        return Optional.empty();
    }

    /** Writes a new exercise folder; never overwrites an existing one. */
    public static Path write(Path practiceDir, String folder, Draft d) {
        try {
            Path base = baseDir(practiceDir);
            Path dir = inside(base, folder);
            if (Files.exists(dir, LinkOption.NOFOLLOW_LINKS)) {
                throw new IllegalStateException("exercise folder already exists: " + folder);
            }
            Path pkg = Path.of(PACKAGE);
            Files.createDirectories(dir.resolve("src/main/java").resolve(pkg));
            Files.createDirectories(dir.resolve("src/test/java").resolve(pkg));
            create(dir.resolve("pom.xml"), pomTemplate().replace("@ARTIFACT@", folder));
            create(dir.resolve("README.md"), d.readmeMarkdown());
            create(dir.resolve(".gitignore"), "target/\n.idea/\n*.iml\n");
            create(dir.resolve("src/main/java").resolve(pkg).resolve(d.className() + ".java"), d.mainJava());
            create(dir.resolve("src/test/java").resolve(pkg).resolve(d.className() + "Test.java"), d.testJava());
            return dir;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Reads the surefire report of the exercise's test class, if the tests were run with Maven. */
    public static Optional<TestResult> report(Path practiceDir, String folder, String className) {
        try {
            Path file = inside(baseDir(practiceDir), folder)
                    .resolve("target/surefire-reports/TEST-" + PACKAGE + "." + className + "Test.xml");
            if (!regularFile(file) || Files.size(file) > 5_000_000) {
                return Optional.empty();
            }
            DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
            f.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            f.setExpandEntityReferences(false);
            f.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            f.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
            Element root;
            try (InputStream in = Files.newInputStream(file, LinkOption.NOFOLLOW_LINKS)) {
                root = f.newDocumentBuilder().parse(in).getDocumentElement();
            }
            int tests = intAttr(root, "tests");
            int failed = intAttr(root, "failures") + intAttr(root, "errors");
            int skipped = intAttr(root, "skipped");
            return Optional.of(new TestResult(tests - skipped, failed));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    /** The learner's solution (main class), for the optional teacher review. */
    public static Optional<String> solution(Path practiceDir, String folder, String className) {
        try {
            Path file = inside(baseDir(practiceDir), folder)
                    .resolve("src/main/java").resolve(PACKAGE).resolve(className + ".java");
            if (!regularFile(file) || Files.size(file) > MAX_SOLUTION_BYTES) {
                return Optional.empty();
            }
            return Optional.of(Files.readString(file, StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static Path baseDir(Path practiceDir) throws IOException {
        Files.createDirectories(practiceDir);
        return practiceDir.toRealPath();
    }

    private static Path inside(Path base, String folder) {
        if (folder == null || !folder.matches("[0-9]{2,4}-[a-z0-9-]{1,60}")) {
            throw new IllegalArgumentException("invalid exercise folder");
        }
        Path dir = base.resolve(folder).normalize();
        if (!dir.getParent().equals(base) || Files.isSymbolicLink(dir)) {
            throw new IllegalArgumentException("exercise folder outside the practice directory");
        }
        return dir;
    }

    private static boolean regularFile(Path file) throws IOException {
        if (!Files.exists(file, LinkOption.NOFOLLOW_LINKS)) {
            return false;
        }
        return Files.readAttributes(file, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS).isRegularFile();
    }

    private static void create(Path file, String content) throws IOException {
        Files.writeString(file, content, StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW);
    }

    private static int intAttr(Element e, String name) {
        String v = e.getAttribute(name);
        try {
            return v.isBlank() ? 0 : Integer.parseInt(v.trim());
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    private static String pomTemplate() throws IOException {
        try (InputStream in = PracticeWorkspace.class.getResourceAsStream("/practice/pom.xml")) {
            if (in == null) {
                throw new IOException("practice pom template missing");
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
