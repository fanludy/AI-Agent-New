package com.example.newsagent.recommendation;

import com.example.newsagent.config.AppProperties;
import com.example.newsagent.dto.NewsItemDto;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class CandidateRankingTest {
    @Test
    void recentExposurePenaltyEncouragesRotationWithoutPermanentBlocking() {
        AppProperties properties = new AppProperties();
        properties.getRecommendation().getRecall().setMinPersonalizedScore(0.0);
        NewsItemDto first = news("第一条", "A");
        NewsItemDto second = news("第二条", "B");
        CandidateNews a = CandidateNews.recalled(first, RecallSource.HOT_FRESH, 0.90, "热点");
        CandidateNews b = CandidateNews.recalled(second, RecallSource.HOT_FRESH, 0.86, "热点");
        RecallContext context = new RecallContext(1L, "科技", LocalDateTime.now(), List.of(), List.of(), Set.of(),
                Map.of(), List.of(), List.of(first, second),
                Map.of(CandidateMerger.normalizeUrl(first.url()), 1.0));

        List<CandidateNews> ranked = new CandidateRanker(properties).rank(context, List.of(a, b));

        assertThat(ranked).extracting(candidate -> candidate.news().title())
                .containsExactly("第二条", "第一条");
        assertThat(a.exposurePenalty()).isEqualTo(1.0);
    }

    @Test
    void categoryPageControlsSemanticTagDiversityButNotItsSingleBroadCategory() {
        AppProperties properties = new AppProperties();
        List<CandidateNews> ranked = java.util.stream.IntStream.rangeClosed(1, 6).mapToObj(index -> {
            CandidateNews candidate = CandidateNews.recalled(news("候选" + index, index <= 3 ? "AI Agent" : "芯片"),
                    RecallSource.HOT_FRESH, 1.0 - index * 0.01, "热点");
            candidate.finalScore(1.0 - index * 0.01);
            return candidate;
        }).toList();
        RecallContext context = new RecallContext(1L, "科技", LocalDateTime.now(), List.of(), List.of(), Set.of(),
                Map.of(), List.of(), ranked.stream().map(CandidateNews::news).toList(), Map.of());

        List<CandidateNews> selected = new DiversityReranker(properties).rerank(context, ranked);

        assertThat(selected).hasSize(4);
        assertThat(selected).extracting(candidate -> candidate.news().semanticTag())
                .containsExactly("AI Agent", "AI Agent", "芯片", "芯片");
    }

    @Test
    void allCategoryPreventsOneBroadCategoryFromMonopolizingTopSix() {
        AppProperties properties = new AppProperties();
        List<CandidateNews> ranked = java.util.stream.IntStream.rangeClosed(1, 9).mapToObj(index -> {
            String category = index <= 6 ? "科技" : "健康";
            NewsItemDto item = new NewsItemDto("候选" + index, "摘要", "", category, "主题" + index,
                    "demo://all-" + index, "测试", LocalDateTime.now(), "REMOTE_DESCRIPTION");
            CandidateNews candidate = CandidateNews.recalled(item, RecallSource.HOT_FRESH,
                    1.0 - index * 0.01, "热点");
            candidate.finalScore(1.0 - index * 0.01);
            return candidate;
        }).toList();
        RecallContext context = new RecallContext(1L, "全部", LocalDateTime.now(), List.of(), List.of(), Set.of(),
                Map.of(), List.of(), ranked.stream().map(CandidateNews::news).toList(), Map.of());

        List<CandidateNews> selected = new DiversityReranker(properties).rerank(context, ranked);

        assertThat(selected).hasSize(6);
        assertThat(selected.stream().filter(item -> "科技".equals(item.news().broadCategory())).count()).isEqualTo(3);
        assertThat(selected.stream().filter(item -> "健康".equals(item.news().broadCategory())).count()).isEqualTo(3);
    }

    private NewsItemDto news(String title, String tag) {
        return new NewsItemDto(title, "摘要", "", "科技", tag,
                "demo://" + title, "测试", LocalDateTime.now(), "REMOTE_DESCRIPTION");
    }
}
