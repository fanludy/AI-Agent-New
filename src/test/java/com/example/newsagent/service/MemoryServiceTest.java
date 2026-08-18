package com.example.newsagent.service;

import com.example.newsagent.entity.KnowledgeMemory;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class MemoryServiceTest {
    private static final int MAX = KnowledgeMemory.MAX_TEXT_CONTENT_LENGTH;

    @Test
    void keepsShortValueUnchanged() {
        String value = "a".repeat(100);
        assertThat(MemoryService.abbreviate(value, MAX)).isEqualTo(value).hasSize(100);
    }

    @Test
    void keepsValueExactlyAtLimitWithoutEllipsis() {
        String value = "a".repeat(MAX);
        assertThat(MemoryService.abbreviate(value, MAX)).isEqualTo(value).hasSize(MAX).doesNotEndWith("…");
    }

    @Test
    void includesEllipsisInsideLimitForValueOneCharacterOver() {
        String result = MemoryService.abbreviate("a".repeat(MAX + 1), MAX);
        assertThat(result).hasSize(MAX).endsWith("…");
    }

    @Test
    void safelyAbbreviatesVeryLongValue() {
        String result = MemoryService.abbreviate("a".repeat(5_000), MAX);
        assertThat(result).hasSize(MAX).endsWith("…");
    }

    @Test
    void handlesEmptyAndNullValues() {
        assertThat(MemoryService.abbreviate("", MAX)).isEmpty();
        assertThat(MemoryService.abbreviate(null, MAX)).isNull();
    }

    @Test
    void handlesNonPositiveMaximum() {
        assertThat(MemoryService.abbreviate("abc", 0)).isEmpty();
        assertThat(MemoryService.abbreviate("abc", -1)).isEmpty();
    }

    @Test
    void handlesMaximumOfOneWithoutSubstringError() {
        assertThat(MemoryService.abbreviate("abc", 1)).isEqualTo("…").hasSize(1);
        assertThat(MemoryService.abbreviate("a", 1)).isEqualTo("a");
    }
}
