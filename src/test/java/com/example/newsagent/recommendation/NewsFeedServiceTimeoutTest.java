package com.example.newsagent.recommendation;

import com.example.newsagent.config.AppProperties;
import com.example.newsagent.dto.NewsItemDto;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class NewsFeedServiceTimeoutTest {
    @Test
    void pageKeepsTopSixFromFastChannelsWhenTwoChannelsTimeout() {
        AppProperties properties = new AppProperties();
        properties.getRecommendation().getRecall().setOverallTimeoutMillis(250);
        properties.getRecommendation().getRecall().setChannelTimeoutMillis(1_000);
        List<NewsItemDto> pool = IntStream.rangeClosed(1, 8)
                .mapToObj(index -> news("新闻" + index, "主题" + index)).toList();
        RecallContext context = new RecallContext(1L, "科技", LocalDateTime.now(), List.of(), List.of(),
                Set.of(), Map.of("主题1", 1.0), List.of(), pool, Map.of());
        List<CandidateNews> recent = IntStream.range(0, 3)
                .mapToObj(index -> CandidateNews.recalled(pool.get(index), RecallSource.RECENT_INTEREST,
                        0.95 - index * 0.02, pool.get(index).semanticTag())).toList();
        List<CandidateNews> hot = IntStream.range(3, 6)
                .mapToObj(index -> CandidateNews.recalled(pool.get(index), RecallSource.HOT_FRESH,
                        0.95 - index * 0.02, "热点")).toList();
        List<RecallChannel> channels = List.of(channel(RecallSource.RECENT_INTEREST, 20, recent),
                channel(RecallSource.HOT_FRESH, 30, hot), channel(RecallSource.SEMANTIC, 2_000, List.of()),
                channel(RecallSource.EXPLORATION, 2_000, List.of()));
        CurrentNewsPoolService poolService = mock(CurrentNewsPoolService.class);
        RecallContextFactory contextFactory = mock(RecallContextFactory.class);
        when(poolService.currentPoolResult("科技", 1, false))
                .thenReturn(new CurrentNewsPoolService.PoolLoadResult(pool, true, 0));
        when(contextFactory.create(1L, "科技", pool)).thenReturn(context);
        ExecutorService executor = Executors.newFixedThreadPool(4);
        try {
            PreferenceFilter preferenceFilter = new PreferenceFilter();
            MultiChannelRecallService multiRecall = new MultiChannelRecallService(contextFactory,
                    poolService, channels, new CandidateMerger(), preferenceFilter,
                    new RecentlyReadFilter(properties), new CandidateRanker(properties),
                    new DiversityReranker(properties), executor, properties);
            NewsFeedService feedService = new NewsFeedService(poolService, contextFactory, multiRecall,
                    preferenceFilter, new NewsFeedComposer(properties),
                    new RecommendationExposureTracker(properties));

            NewsFeedResult result = feedService.build(1L, "科技", 1, false);

            assertThat(result.recall().status()).isEqualTo(MultiRecallStatus.PARTIAL_SUCCESS);
            assertThat(result.personalized()).hasSize(6);
            assertThat(result.items().subList(0, 6)).extracting(NewsItemDto::url)
                    .containsExactlyElementsOf(result.personalized().stream()
                            .map(candidate -> candidate.news().url()).toList());
        } finally {
            executor.shutdownNow();
        }
    }

    private RecallChannel channel(RecallSource source, long delayMs, List<CandidateNews> candidates) {
        return new RecallChannel() {
            public RecallSource source() { return source; }
            public List<CandidateNews> recall(RecallContext ignored) {
                try {
                    Thread.sleep(delayMs);
                    return candidates;
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException(interrupted);
                }
            }
        };
    }

    private NewsItemDto news(String title, String tag) {
        return new NewsItemDto(title, title + "摘要", "", "科技", tag,
                "https://example.test/" + title, "测试", LocalDateTime.now(), "REMOTE_DESCRIPTION");
    }
}
