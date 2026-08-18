package com.example.newsagent.recommendation;

import com.example.newsagent.config.AppProperties;
import com.example.newsagent.dto.NewsItemDto;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

class NewsFeedComposerTest {
    private final AppProperties properties = new AppProperties();
    private final NewsFeedComposer composer = new NewsFeedComposer(properties);

    @Test
    void personalizedTopSixPrecedesDeduplicatedNaturalFeed() {
        List<CandidateNews> personalized = IntStream.rangeClosed(1, 6)
                .mapToObj(index -> CandidateNews.recalled(news("P" + index), RecallSource.HOT_FRESH, 0.9, "热点"))
                .toList();
        List<NewsItemDto> natural = IntStream.rangeClosed(4, 12).mapToObj(index ->
                index <= 6 ? personalized.get(index - 1).news() : news("N" + index)).toList();

        List<NewsItemDto> result = composer.compose(personalized, natural);

        assertThat(result.subList(0, 6)).extracting(NewsItemDto::title)
                .containsExactly("P1", "P2", "P3", "P4", "P5", "P6");
        assertThat(result.get(6).title()).isEqualTo("N7");
        assertThat(result).extracting(NewsItemDto::url).doesNotHaveDuplicates();
    }

    @Test
    void naturalFeedSafelyFillsHeadWhenOnlyThreePersonalizedCandidatesQualify() {
        List<CandidateNews> personalized = List.of(
                CandidateNews.recalled(news("P1"), RecallSource.RECENT_INTEREST, 0.9, "睡眠"),
                CandidateNews.recalled(news("P2"), RecallSource.SEMANTIC, 0.8, "向量"),
                CandidateNews.recalled(news("P3"), RecallSource.EXPLORATION, 0.7, "营养"));
        List<NewsItemDto> natural = List.of(news("N1"), news("N2"), news("N3"), news("N4"));

        List<NewsItemDto> result = composer.compose(personalized, natural);

        assertThat(result).extracting(NewsItemDto::title)
                .containsExactly("P1", "P2", "P3", "N1", "N2", "N3", "N4");
    }

    private NewsItemDto news(String title) {
        return new NewsItemDto(title, title + "摘要", "", "科技", title,
                "https://example.test/" + title, "测试", LocalDateTime.now(), "REMOTE_DESCRIPTION");
    }
}
