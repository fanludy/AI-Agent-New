package com.example.newsagent.recommendation;

import com.example.newsagent.dto.NewsItemDto;
import com.example.newsagent.entity.Preference;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class PreferenceFilterTest {
    @Test
    void onePreloadedBlockedPreferenceFiltersPersonalizedAndNaturalNews() {
        NewsItemDto blocked = news("AI Agent", "AI Agent");
        NewsItemDto allowed = news("芯片进展", "芯片");
        RecallContext context = new RecallContext(1L, "科技", LocalDateTime.now(), List.of(),
                List.of(new Preference(1L, "AI Agent", "科技", true)), Set.of(), Map.of(), List.of(),
                List.of(blocked, allowed), Map.of());
        PreferenceFilter filter = new PreferenceFilter();

        assertThat(filter.filterNews(context, List.of(blocked, allowed))).containsExactly(allowed);
        assertThat(filter.filter(context, List.of(
                CandidateNews.recalled(blocked, RecallSource.RECENT_INTEREST, 1.0, "AI Agent"),
                CandidateNews.recalled(allowed, RecallSource.HOT_FRESH, 0.8, "热点"))))
                .singleElement().satisfies(candidate -> assertThat(candidate.news()).isEqualTo(allowed));
    }

    private NewsItemDto news(String title, String tag) {
        return new NewsItemDto(title, title + "摘要", "", "科技", tag, "demo://" + title,
                "测试", LocalDateTime.now(), "REMOTE_DESCRIPTION");
    }
}
