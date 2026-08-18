package com.example.newsagent.recommendation;

import com.example.newsagent.dto.NewsItemDto;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CandidateMergerTest {
    private final CandidateMerger merger = new CandidateMerger();

    @Test
    void mergesTrackingUrlAndNormalizedTitleWhileKeepingAllRecallSignals() {
        NewsItemDto first = news("AI Agent 进入企业", "https://example.test/a?utm_source=x&id=7");
        NewsItemDto second = news("AI Agent：进入企业！", "https://example.test/a?id=7#from");

        List<CandidateNews> result = merger.merge(List.of(
                CandidateNews.recalled(first, RecallSource.RECENT_INTEREST, 0.8, "AI Agent"),
                CandidateNews.recalled(second, RecallSource.SEMANTIC, 0.7, "用户阅读向量")));

        assertThat(result).hasSize(1);
        assertThat(result.get(0).recallSources())
                .containsExactlyInAnyOrder(RecallSource.RECENT_INTEREST, RecallSource.SEMANTIC);
        assertThat(result.get(0).candidateId()).hasSize(24);
    }

    private NewsItemDto news(String title, String url) {
        return new NewsItemDto(title, "摘要", "", "科技", "AI Agent", url,
                "测试", LocalDateTime.now(), "REMOTE_DESCRIPTION");
    }
}
