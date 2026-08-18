package com.example.newsagent.recommendation;

import com.example.newsagent.config.AppProperties;
import com.example.newsagent.dto.NewsItemDto;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MultiChannelRecallServiceTest {
    @Test
    void agentLoadsCurrentPoolOnceAndSharesItAcrossAllChannels() {
        AppProperties properties = new AppProperties();
        NewsItemDto item = news("共享新闻池", "demo://shared", "芯片");
        List<NewsItemDto> pool = List.of(item);
        RecallContext context = context(pool);
        RecallContextFactory contextFactory = mock(RecallContextFactory.class);
        CurrentNewsPoolService poolService = mock(CurrentNewsPoolService.class);
        when(poolService.currentPoolResult("全部", 1, false))
                .thenReturn(new CurrentNewsPoolService.PoolLoadResult(pool, true, 0));
        when(contextFactory.create(3L, "全部", pool)).thenReturn(context);
        List<RecallChannel> channels = java.util.Arrays.stream(RecallSource.values())
                .<RecallChannel>map(source -> new RecallChannel() {
                    public RecallSource source() { return source; }
                    public List<CandidateNews> recall(RecallContext received) {
                        assertThat(received.currentNewsPool()).isSameAs(context.currentNewsPool());
                        return source == RecallSource.HOT_FRESH
                                ? List.of(CandidateNews.recalled(item, source, 0.9, "热点")) : List.of();
                    }
                }).toList();
        MultiChannelRecallService service = new MultiChannelRecallService(contextFactory, poolService, channels,
                new CandidateMerger(), new PreferenceFilter(), new RecentlyReadFilter(properties),
                new CandidateRanker(properties), new DiversityReranker(properties), Runnable::run, properties);

        MultiRecallResult result = service.recall(3L);

        assertThat(result.candidates()).hasSize(1);
        verify(poolService, times(1)).currentPoolResult("全部", 1, false);
        verify(contextFactory, times(1)).create(3L, "全部", pool);
    }

    @Test
    void keepsCompletedChannelsAtFiveSecondOverallDeadline() {
        AppProperties properties = new AppProperties();
        properties.getRecommendation().getRecall().setChannelTimeoutMillis(10_000);
        properties.getRecommendation().getRecall().setOverallTimeoutMillis(5_000);
        NewsItemDto recentNews = news("近期兴趣候选", "demo://recent", "AI Agent");
        NewsItemDto hotNews = news("热点候选", "demo://hot", "机器人");
        RecallContext context = context(List.of(recentNews, hotNews));
        List<RecallChannel> channels = List.of(
                delayed(RecallSource.RECENT_INTEREST, 50,
                        List.of(CandidateNews.recalled(recentNews, RecallSource.RECENT_INTEREST, 0.9, "AI Agent"))),
                delayed(RecallSource.HOT_FRESH, 70,
                        List.of(CandidateNews.recalled(hotNews, RecallSource.HOT_FRESH, 0.9, "热点"))),
                delayed(RecallSource.SEMANTIC, 8_000, List.of()),
                delayed(RecallSource.EXPLORATION, 8_000, List.of()));
        ExecutorService executor = Executors.newFixedThreadPool(4);
        try {
            long started = System.nanoTime();
            MultiRecallResult result = service(properties, channels, executor).recall(context);
            long latencyMs = (System.nanoTime() - started) / 1_000_000;

            assertThat(latencyMs).isBetween(4_700L, 6_000L);
            assertThat(result.status()).isEqualTo(MultiRecallStatus.PARTIAL_SUCCESS);
            assertThat(result.candidates()).extracting(candidate -> candidate.news().title())
                    .containsExactlyInAnyOrder("近期兴趣候选", "热点候选");
            assertThat(result.channelResults().get(RecallSource.RECENT_INTEREST).status())
                    .isEqualTo(ChannelStatus.SUCCESS);
            assertThat(result.channelResults().get(RecallSource.HOT_FRESH).status())
                    .isEqualTo(ChannelStatus.SUCCESS);
            assertThat(result.channelResults().get(RecallSource.SEMANTIC).status())
                    .isEqualTo(ChannelStatus.TIMEOUT);
            assertThat(result.channelResults().get(RecallSource.EXPLORATION).status())
                    .isEqualTo(ChannelStatus.TIMEOUT);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void allChannelTimeoutsAreErrorRatherThanNoMatch() {
        AppProperties properties = new AppProperties();
        properties.getRecommendation().getRecall().setChannelTimeoutMillis(1_000);
        properties.getRecommendation().getRecall().setOverallTimeoutMillis(200);
        List<RecallChannel> channels = java.util.Arrays.stream(RecallSource.values())
                .map(source -> delayed(source, 2_000, List.of())).toList();
        ExecutorService executor = Executors.newFixedThreadPool(4);
        try {
            MultiRecallResult result = service(properties, channels, executor).recall(context(List.of()));

            assertThat(result.status()).isEqualTo(MultiRecallStatus.ERROR);
            assertThat(result.failureType()).isEqualTo("ALL_CHANNELS_FAILED");
            assertThat(result.failedChannels()).containsExactlyInAnyOrder(RecallSource.values());
            assertThat(result.channelResults().values()).allMatch(channel -> channel.status() == ChannelStatus.TIMEOUT);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void allNormallyEmptyChannelsAreGenuineNoMatch() {
        AppProperties properties = new AppProperties();
        List<RecallChannel> channels = java.util.Arrays.stream(RecallSource.values())
                .map(source -> channel(source)).toList();

        MultiRecallResult result = service(properties, channels).recall(context(List.of()));

        assertThat(result.status()).isEqualTo(MultiRecallStatus.NO_MATCH);
        assertThat(result.executionSuccess()).isTrue();
        assertThat(result.channelResults().values()).allMatch(channel -> channel.status() == ChannelStatus.EMPTY);
    }

    @Test
    void currentNewsPoolFailureIsReportedAsPreparationError() {
        AppProperties properties = new AppProperties();
        RecallContextFactory contextFactory = mock(RecallContextFactory.class);
        CurrentNewsPoolService poolService = mock(CurrentNewsPoolService.class);
        when(poolService.currentPoolResult("全部", 1, false))
                .thenThrow(new IllegalStateException("provider unavailable"));
        MultiChannelRecallService service = new MultiChannelRecallService(contextFactory, poolService, List.of(),
                new CandidateMerger(), new PreferenceFilter(), new RecentlyReadFilter(properties),
                new CandidateRanker(properties), new DiversityReranker(properties), Runnable::run, properties);

        MultiRecallResult result = service.recall(7L);

        assertThat(result.status()).isEqualTo(MultiRecallStatus.ERROR);
        assertThat(result.failureStage()).isEqualTo(RecallFailureStage.CURRENT_NEWS_POOL);
        assertThat(result.failureMessage()).contains("provider unavailable");
        verifyNoInteractions(contextFactory);
    }

    @Test
    void keepsHealthyCandidatesWhenOneChannelFails() {
        AppProperties properties = new AppProperties();
        RecallContextFactory contextFactory = mock(RecallContextFactory.class);
        NewsItemDto news = new NewsItemDto("热点候选", "摘要", "", "科技", "机器人",
                "demo://hot", "测试", LocalDateTime.now(), "REMOTE_DESCRIPTION");
        RecallContext context = new RecallContext(3L, "科技", LocalDateTime.now(), List.of(), List.of(),
                Set.of(), Map.of(), List.of(), List.of(news), Map.of());
        RecallChannel healthy = new RecallChannel() {
            public RecallSource source() { return RecallSource.HOT_FRESH; }
            public List<CandidateNews> recall(RecallContext ignored) {
                return List.of(CandidateNews.recalled(news, source(), 0.9, "热点"));
            }
        };
        RecallChannel broken = new RecallChannel() {
            public RecallSource source() { return RecallSource.SEMANTIC; }
            public List<CandidateNews> recall(RecallContext ignored) { throw new IllegalStateException("向量服务不可用"); }
        };
        CandidateMerger merger = new CandidateMerger();
        Executor direct = Runnable::run;
        MultiChannelRecallService service = new MultiChannelRecallService(contextFactory,
                mock(CurrentNewsPoolService.class), List.of(healthy, broken),
                merger, new PreferenceFilter(), new RecentlyReadFilter(properties), new CandidateRanker(properties),
                new DiversityReranker(properties), direct, properties);

        MultiRecallResult result = service.recall(context);

        assertThat(result.candidates()).hasSize(1);
        assertThat(result.status()).isEqualTo(MultiRecallStatus.PARTIAL_SUCCESS);
        assertThat(result.failedChannels()).containsExactly(RecallSource.SEMANTIC);
        assertThat(result.channelCounts()).containsEntry(RecallSource.HOT_FRESH, 1)
                .containsEntry(RecallSource.SEMANTIC, 0);
    }

    @Test
    void mergesMultiHitNewsOnceAndRejectsCandidateOutsideSelectedCategory() {
        AppProperties properties = new AppProperties();
        NewsItemDto tech = new NewsItemDto("AI Agent", "摘要", "", "科技", "AI Agent",
                "demo://same", "测试", LocalDateTime.now(), "REMOTE_DESCRIPTION");
        NewsItemDto health = new NewsItemDto("睡眠", "摘要", "", "健康", "睡眠健康",
                "demo://health", "测试", LocalDateTime.now(), "REMOTE_DESCRIPTION");
        RecallChannel recent = channel(RecallSource.RECENT_INTEREST,
                CandidateNews.recalled(tech, RecallSource.RECENT_INTEREST, 0.9, "AI Agent"));
        RecallChannel semantic = channel(RecallSource.SEMANTIC,
                CandidateNews.recalled(tech, RecallSource.SEMANTIC, 0.8, "用户阅读向量"));
        RecallChannel wrongCategory = channel(RecallSource.HOT_FRESH,
                CandidateNews.recalled(health, RecallSource.HOT_FRESH, 1.0, "热点"));
        RecallContext context = new RecallContext(3L, "科技", LocalDateTime.now(), List.of(), List.of(),
                Set.of(), Map.of("AI Agent", 1.0), List.of(), List.of(tech), Map.of());

        MultiRecallResult result = service(properties, List.of(recent, semantic, wrongCategory)).recall(context);

        assertThat(result.candidates()).singleElement().satisfies(candidate -> {
            assertThat(candidate.news()).isEqualTo(tech);
            assertThat(candidate.recallSources())
                    .containsExactlyInAnyOrder(RecallSource.RECENT_INTEREST, RecallSource.SEMANTIC);
        });
    }

    @Test
    void recentlyReadUrlCannotReenterPersonalizedHead() {
        AppProperties properties = new AppProperties();
        NewsItemDto read = new NewsItemDto("刚读过", "摘要", "", "科技", "芯片",
                "https://example.test/read", "测试", LocalDateTime.now(), "REMOTE_DESCRIPTION");
        RecallContext context = new RecallContext(3L, "科技", LocalDateTime.now(), List.of(), List.of(),
                Set.of(CandidateMerger.normalizeUrl(read.url())), Map.of(), List.of(), List.of(read), Map.of());

        MultiRecallResult result = service(properties, List.of(channel(RecallSource.HOT_FRESH,
                CandidateNews.recalled(read, RecallSource.HOT_FRESH, 0.9, "热点")))).recall(context);

        assertThat(result.candidates()).isEmpty();
    }

    private RecallChannel channel(RecallSource source, CandidateNews candidate) {
        return new RecallChannel() {
            public RecallSource source() { return source; }
            public List<CandidateNews> recall(RecallContext ignored) { return List.of(candidate); }
        };
    }

    private RecallChannel channel(RecallSource source) {
        return new RecallChannel() {
            public RecallSource source() { return source; }
            public List<CandidateNews> recall(RecallContext ignored) { return List.of(); }
        };
    }

    private RecallChannel delayed(RecallSource source, long delayMs, List<CandidateNews> candidates) {
        return new RecallChannel() {
            public RecallSource source() { return source; }
            public List<CandidateNews> recall(RecallContext ignored) {
                try {
                    Thread.sleep(delayMs);
                    return candidates;
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException("channel interrupted", interrupted);
                }
            }
        };
    }

    private RecallContext context(List<NewsItemDto> pool) {
        return new RecallContext(3L, "科技", LocalDateTime.now(), List.of(), List.of(),
                Set.of(), Map.of("AI Agent", 1.0), List.of(), pool, Map.of());
    }

    private NewsItemDto news(String title, String url, String tag) {
        return new NewsItemDto(title, "摘要", "", "科技", tag, url,
                "测试", LocalDateTime.now(), "REMOTE_DESCRIPTION");
    }

    private MultiChannelRecallService service(AppProperties properties, List<RecallChannel> channels) {
        return service(properties, channels, Runnable::run);
    }

    private MultiChannelRecallService service(AppProperties properties, List<RecallChannel> channels,
                                              Executor executor) {
        return new MultiChannelRecallService(mock(RecallContextFactory.class), mock(CurrentNewsPoolService.class),
                channels, new CandidateMerger(), new PreferenceFilter(), new RecentlyReadFilter(properties),
                new CandidateRanker(properties), new DiversityReranker(properties), executor, properties);
    }
}
