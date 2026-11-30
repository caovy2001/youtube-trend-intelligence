package com.example.youtubetrend.keyword;

import com.example.youtubetrend.keyword.model.Keyword;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class KeywordNormalizationTest {
    @Test
    void shouldNormalizeVietnameseAccentsAndSpecialD() {
        assertEquals("dien thoai thong minh", Keyword.normalize("Điện thoại thông minh"));
        assertEquals(Keyword.normalize("Điện thoại thông minh"),
            Keyword.normalize("DIEN   THOAI THONG MINH"));
    }

    @Test
    void shouldPreserveNonLatinWritingSystems() {
        assertEquals("人工智能", Keyword.normalize("人工智能"));
        assertEquals("인공지능", Keyword.normalize("인공지능"));
        assertEquals("наука", Keyword.normalize("НАУКА"));
    }

    @Test
    void shouldNormalizePunctuationAndWhitespace() {
        assertEquals("ai video tools", Keyword.normalize("  AI---video, tools!  "));
        assertFalse(Keyword.normalize("   ").length() > 0);
    }
}
