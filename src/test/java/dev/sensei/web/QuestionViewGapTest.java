package dev.sensei.web;

import static org.assertj.core.api.Assertions.assertThat;

import dev.sensei.lesson.QuestionType;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * @author ricardogtx
 */
class QuestionViewGapTest {

    private static Views.QuestionView view(QuestionType type, String html) {
        return new Views.QuestionView(1L, 1, type, html, List.of(), "", "", null, "", null, 0, List.of(), false);
    }

    @Test
    void splitsPromptAtTheGap() {
        Views.QuestionView q = view(QuestionType.FILL_BLANK, "<blockquote><p>B: No, he _____.</p></blockquote>");
        assertThat(q.hasInlineGap()).isTrue();
        assertThat(q.promptBeforeGap()).isEqualTo("<blockquote><p>B: No, he ");
        assertThat(q.promptAfterGap()).isEqualTo(".</p></blockquote>");
    }

    @Test
    void ignoresUnderscoresInsideTagsAndOtherTypes() {
        assertThat(view(QuestionType.FILL_BLANK, "<a href=\"https://x.dev/a___b\">link</a>").hasInlineGap()).isFalse();
        assertThat(view(QuestionType.FREE_TEXT, "<p>He _____.</p>").hasInlineGap()).isFalse();
        assertThat(view(QuestionType.FILL_BLANK, "<p>No gap here</p>").hasInlineGap()).isFalse();
    }

    @Test
    void turnsCrossMarksIntoEmoji() {
        assertThat(LessonQueries.teacherMarks("× **have written** → writes\n- ✗ wrong\n3 × 4"))
                .isEqualTo("❌ **have written** → writes\n- ❌ wrong\n3 × 4");
        assertThat(LessonQueries.teacherMarks("**want to** × **be used to**")).isEqualTo("**want to** vs. **be used to**");
    }
}
