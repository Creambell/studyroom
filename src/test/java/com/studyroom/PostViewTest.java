package com.studyroom;

import com.studyroom.post.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

class PostViewTest {
    private String excerpt(String content) {
        return PostView.from(new Post("제목", "작성자", content, Category.FREE, "unused")).getExcerpt();
    }

    @Test
    void emojiAtTruncationBoundaryRemainsIntact() {
        String prefix = "가".repeat(109) + "😀";
        assertThat(excerpt(prefix + "다음 내용")).isEqualTo(prefix + "…");
    }

    @Test
    void keepsCompoundEmojiAndCombiningMarksIntact() {
        for (String character : java.util.List.of("👩‍💻", "🇰🇷", "e\u0301")) {
            String prefix = "가".repeat(109) + character;
            assertThat(excerpt(prefix)).isEqualTo(prefix);
            assertThat(excerpt(prefix + "다음")).isEqualTo(prefix + "…");
        }
    }

    @Test
    void countsEmojiAsSingleCharactersAndKeepsShortTextUnchanged() {
        assertThat(excerpt("😀".repeat(110))).isEqualTo("😀".repeat(110));
        assertThat(excerpt("😀".repeat(111))).isEqualTo("😀".repeat(110) + "…");
        assertThat(excerpt("  함께\n 공부\t해요  ")).isEqualTo("함께 공부 해요");
        assertThat(excerpt("a".repeat(111))).isEqualTo("a".repeat(110) + "…");
    }
}
