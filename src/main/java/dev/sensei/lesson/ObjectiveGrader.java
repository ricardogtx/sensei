package dev.sensei.lesson;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.Locale;

/**
 * Grades multiple-choice and fill-in-the-blank answers locally, without the model, so the
 * verdict on objective questions cannot be talked into "correct" by a crafted answer.
 *
 * @author ricardogtx
 */
public final class ObjectiveGrader {

    private ObjectiveGrader() {
    }

    public static Verdict grade(QuestionType type, String answerKey, String response) {
        if (answerKey == null || answerKey.isBlank() || response == null) {
            return Verdict.UNKNOWN;
        }
        String r = normalize(response);
        if (r.isEmpty() || r.equals("?")) {
            return Verdict.UNKNOWN;
        }
        return switch (type) {
            case MULTIPLE_CHOICE -> r.equals(normalize(answerKey)) ? Verdict.CORRECT : Verdict.WRONG;
            case FILL_BLANK -> Arrays.stream(answerKey.split("\\|"))
                    .map(ObjectiveGrader::normalize)
                    .anyMatch(r::equals) ? Verdict.CORRECT : Verdict.WRONG;
            default -> Verdict.UNKNOWN;
        };
    }

    static String normalize(String s) {
        String n = Normalizer.normalize(s, Normalizer.Form.NFKC)
                .replace('’', '\'').replace('‘', '\'')
                .toLowerCase(Locale.ROOT).trim()
                .replaceAll("\\s+", " ");
        return n.replaceAll("[.!]+$", "").trim();
    }
}
