package com.example.newsagent.service;

import com.example.newsagent.client.LlmClient;
import com.example.newsagent.client.NewsProvider;
import com.example.newsagent.config.AppProperties;
import com.example.newsagent.dto.NewsItemDto;
import com.example.newsagent.entity.ArticleCache;
import com.example.newsagent.repository.ArticleCacheRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class NewsServiceTaggingTest {
    private SemanticTagService semanticTagService;

    @AfterEach
    void shutdown() {
        if (semanticTagService != null) semanticTagService.shutdownExecutor();
    }

    @Test
    void validArticleCacheSkipsLlmAndProviderCoarseTagCannotOverwriteIt() {
        CountingLlmClient llm = new CountingLlmClient();
        NewsItemDto providerItem = item("综合科技");
        ArticleCache cached = cache("AI Agent");
        NewsService newsService = service(llm, providerItem, new AtomicReference<>(cached));

        List<NewsItemDto> result = newsService.prepareCandidates(List.of(providerItem));

        assertThat(result).singleElement().extracting(NewsItemDto::semanticTag).isEqualTo("AI Agent");
        assertThat(cached.getSemanticTag()).isEqualTo("AI Agent");
        assertThat(llm.calls()).isZero();
    }

    @Test
    void oldLowQualityCacheIsRetaggedOnceAndUpdatedWithValidatedLlmTag() {
        CountingLlmClient llm = new CountingLlmClient();
        ArticleCache cached = cache("综合科技");
        NewsService newsService = service(llm, item("科技"), new AtomicReference<>(cached));

        List<NewsItemDto> result = newsService.prepareCandidates(List.of(item("科技")));

        assertThat(result).singleElement().extracting(NewsItemDto::semanticTag).isEqualTo("AI Agent");
        assertThat(cached.getSemanticTag()).isEqualTo("AI Agent");
        assertThat(llm.calls()).isEqualTo(1);
    }

    @Test
    void articlePersistsRepairedBodyAndCurrentCleanerVersion() {
        CountingLlmClient llm = new CountingLlmClient();
        ArticleCache cached = cache("AI Agent");
        String oldContent = "旧缓存把当前新闻正文、另一篇文章和平台声明错误地拼接在一起。";
        String cleanContent = "第一段是重新抽取的当前文章正文，记录事件背景、参与方和已经公开的事实。\n\n"
                + "第二段继续说明后续安排和影响范围，不再包含其他独立新闻或平台声明。";
        cached.update(cached.getTitle(), cached.getDescription(), oldContent, cached.getBroadCategory(),
                cached.getSemanticTag(), cached.getSource(), cached.getPublishTime(), "SCRAPED_CLEAN_V7");
        AtomicReference<ArticleCache> stored = new AtomicReference<>(cached);
        AtomicInteger saves = new AtomicInteger();
        ArticleContentService contentService = mock(ArticleContentService.class);
        when(contentService.resolve(cached)).thenReturn(new ArticleContentService.ContentResult(
                cleanContent, ArticleContentService.CLEAN_CONTENT_SOURCE));
        NewsService newsService = service(llm, item("AI Agent"), stored, contentService, saves);

        NewsItemDto result = newsService.article(cached.getUrl());

        assertThat(result.content()).isEqualTo(cleanContent).doesNotContain("另一篇文章");
        assertThat(result.contentSource()).isEqualTo(ArticleContentService.CLEAN_CONTENT_SOURCE);
        assertThat(stored.get().getContent()).isEqualTo(cleanContent);
        assertThat(stored.get().getContentSource()).isEqualTo(ArticleContentService.CLEAN_CONTENT_SOURCE);
        assertThat(saves).hasValue(1);
        verify(contentService).resolve(cached);
    }

    private NewsService service(CountingLlmClient llm, NewsItemDto providerItem,
                                AtomicReference<ArticleCache> stored) {
        return service(llm, providerItem, stored, mock(ArticleContentService.class), new AtomicInteger());
    }

    private NewsService service(CountingLlmClient llm, NewsItemDto providerItem,
                                AtomicReference<ArticleCache> stored, ArticleContentService contentService,
                                AtomicInteger saves) {
        AppProperties properties = new AppProperties();
        properties.getTagging().setTimeoutMillis(1_000);
        TagNormalizer normalizer = new TagNormalizer();
        semanticTagService = new SemanticTagService(llm, new ObjectMapper(), properties,
                normalizer, new TagValidator(normalizer));

        NewsProvider provider = mock(NewsProvider.class);
        ArticleCacheRepository repository = mock(ArticleCacheRepository.class);
        PreferenceService preferenceService = mock(PreferenceService.class);
        when(provider.search(any(), anyInt())).thenReturn(List.of(providerItem));
        when(repository.findAllByUrlIn(any())).thenAnswer(invocation ->
                stored.get() == null ? List.of() : List.of(stored.get()));
        when(repository.findByUrl(providerItem.url())).thenAnswer(invocation -> Optional.ofNullable(stored.get()));
        when(repository.save(any(ArticleCache.class))).thenAnswer(invocation -> {
            ArticleCache value = invocation.getArgument(0);
            stored.set(value);
            saves.incrementAndGet();
            return value;
        });
        when(preferenceService.isBlocked(anyLong(), any(NewsItemDto.class))).thenReturn(false);
        NewsCandidatePreparationService preparation = new NewsCandidatePreparationService(
                repository, contentService, semanticTagService);
        return new NewsService(provider, repository, contentService, preferenceService, semanticTagService,
                preparation, mock(com.example.newsagent.recommendation.NewsFeedService.class));
    }

    private NewsItemDto item(String semanticTag) {
        return new NewsItemDto("AI Agent进入企业工作流", "企业部署智能体并调用业务工具。", "",
                "科技", semanticTag, "demo://cache/tagging", "测试来源", LocalDateTime.now(),
                ArticleContentService.REMOTE_DESCRIPTION_SOURCE);
    }

    private ArticleCache cache(String semanticTag) {
        NewsItemDto item = item(semanticTag);
        return new ArticleCache(item.title(), item.description(), item.content(), item.broadCategory(), semanticTag,
                item.url(), item.source(), item.publishTime(), item.contentSource());
    }

    private static class CountingLlmClient implements LlmClient {
        private final AtomicInteger calls = new AtomicInteger();

        @Override
        public ChatResponse chat(List<ChatMessage> messages, JsonNode toolDefinitions) {
            return new ChatResponse("", List.of());
        }

        @Override
        public String complete(String systemPrompt, String userPrompt) {
            calls.incrementAndGet();
            try {
                JsonNode request = new ObjectMapper().readTree(userPrompt);
                String requestId = request.path("items").path(0).path("requestId").asText();
                return "{\"items\":[{\"requestId\":\"" + requestId
                        + "\",\"semanticTag\":\"AI智能体\",\"confidence\":0.94}]}";
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        }

        int calls() { return calls.get(); }
    }
}
