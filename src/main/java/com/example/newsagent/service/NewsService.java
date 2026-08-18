package com.example.newsagent.service;

import com.example.newsagent.client.NewsProvider;
import com.example.newsagent.dto.NewsItemDto;
import com.example.newsagent.entity.ArticleCache;
import com.example.newsagent.repository.ArticleCacheRepository;
import com.example.newsagent.recommendation.NewsFeedService;
import com.example.newsagent.recommendation.RecallTrigger;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class NewsService {
    private static final Logger log = LoggerFactory.getLogger(NewsService.class);
    public static final List<String> CATEGORIES = List.of("全部", "科技", "健康", "财经", "教育", "环保");
    public static final int MAX_FEED_BATCH = 5;

    private final NewsProvider provider;
    private final ArticleCacheRepository repository;
    private final ArticleContentService contentService;
    private final PreferenceService preferenceService;
    private final SemanticTagService semanticTagService;
    private final NewsCandidatePreparationService preparationService;
    private final NewsFeedService newsFeedService;

    public NewsService(NewsProvider provider, ArticleCacheRepository repository,
                       ArticleContentService contentService, PreferenceService preferenceService,
                       SemanticTagService semanticTagService,
                       NewsCandidatePreparationService preparationService,
                       NewsFeedService newsFeedService) {
        this.provider = provider;
        this.repository = repository;
        this.contentService = contentService;
        this.preferenceService = preferenceService;
        this.semanticTagService = semanticTagService;
        this.preparationService = preparationService;
        this.newsFeedService = newsFeedService;
    }

    public List<NewsItemDto> list(Long userId, String category) {
        return list(userId, category, 1, false);
    }

    public List<NewsItemDto> list(Long userId, String category, int batch, boolean refresh) {
        return list(userId, category, batch, refresh, RecallTrigger.PAGE_REFRESH);
    }

    public List<NewsItemDto> list(Long userId, String category, int batch, boolean refresh,
                                  RecallTrigger trigger) {
        return newsFeedService.build(userId, normalizeCategory(category), normalizeBatch(batch), refresh, trigger).items();
    }

    public List<NewsItemDto> cachedList(Long userId, String category) {
        String selected = normalizeCategory(category);
        List<ArticleCache> cached = "全部".equals(selected)
                ? repository.findTop20ByOrderByPublishTimeDesc()
                : repository.findTop20ByBroadCategoryOrderByPublishTimeDesc(selected);
        if (cached == null) return List.of();
        return preferenceService.filterAllowed(userId, cached.stream().map(this::toDto).toList());
    }

    public static String normalizeCategory(String category) {
        return category != null && CATEGORIES.contains(category.trim()) ? category.trim() : "全部";
    }

    public static int normalizeBatch(int batch) {
        return Math.max(1, Math.min(batch, MAX_FEED_BATCH));
    }

    @Transactional
    public NewsItemDto article(String url) {
        ArticleCache article = repository.findByUrl(url).orElseGet(() -> {
            preparationService.prepare(provider.search("全部", 20));
            return repository.findByUrl(url).orElseThrow(() -> new IllegalArgumentException("未找到该新闻"));
        });
        ArticleContentService.ContentResult content = contentService.resolve(article);
        String semanticTag = semanticTagService.resolveSemanticTag(article.getTitle(), article.getDescription(),
                content.content(), article.getBroadCategory(), article.getSemanticTag());
        boolean contentChanged = !content.content().equals(article.getContent());
        boolean sourceChanged = !content.source().equals(article.getContentSource());
        if (contentChanged || sourceChanged
                || !semanticTag.equals(article.getSemanticTag())) {
            String previousSource = article.getContentSource();
            int previousLength = article.getContent() == null ? 0 : article.getContent().length();
            article.update(article.getTitle(), article.getDescription(), content.content(), article.getBroadCategory(),
                    semanticTag, article.getSource(), article.getPublishTime(), content.source());
            repository.save(article);
            if (contentChanged || sourceChanged) {
                log.info("ARTICLE_CACHE_REPLACED url={} oldSource={} newSource={} oldLength={} newLength={} " +
                                "contentChanged={} sourceChanged={}", article.getUrl(), previousSource,
                        content.source(), previousLength, content.content().length(), contentChanged, sourceChanged);
            }
        }
        return toDto(article);
    }

    public List<NewsItemDto> searchForAgent(Long userId, String keyword, int limit) {
        return preferenceService.filterAllowed(userId,
                preparationService.prepare(provider.search(keyword, limit * 2))).stream().limit(limit).toList();
    }

    /** Provider 搜索 + 统一语义标签与文章缓存，不执行用户偏好查询，供独立召回通道复用。 */
    public List<NewsItemDto> searchCurrent(String keyword, int limit) {
        return preparationService.prepare(provider.search(keyword, Math.max(1, limit)));
    }

    public List<NewsItemDto> prepareCandidates(List<NewsItemDto> fetched) {
        return preparationService.prepare(fetched);
    }

    private NewsItemDto toDto(ArticleCache article) {
        return new NewsItemDto(article.getTitle(), article.getDescription(), article.getContent(),
                article.getBroadCategory(), article.getSemanticTag(), article.getUrl(), article.getSource(),
                article.getPublishTime(), article.getContentSource());
    }
}
