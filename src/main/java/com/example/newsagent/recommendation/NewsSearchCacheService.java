package com.example.newsagent.recommendation;

import com.example.newsagent.config.AppProperties;
import com.example.newsagent.dto.NewsItemDto;
import com.example.newsagent.client.NewsProvider;
import com.example.newsagent.service.NewsCandidatePreparationService;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class NewsSearchCacheService {
    private final NewsProvider newsProvider;
    private final NewsCandidatePreparationService preparationService;
    private final AppProperties.Recall properties;
    private final ConcurrentHashMap<SearchKey, CacheEntry> cache = new ConcurrentHashMap<>();
    private final ArticleCacheMutationCoordinator mutationCoordinator;

    public NewsSearchCacheService(NewsProvider newsProvider,
                                  NewsCandidatePreparationService preparationService,
                                  AppProperties appProperties,
                                  ArticleCacheMutationCoordinator mutationCoordinator) {
        this.newsProvider = newsProvider;
        this.preparationService = preparationService;
        this.properties = appProperties.getRecommendation().getRecall();
        this.mutationCoordinator = mutationCoordinator;
    }

    public List<NewsItemDto> search(String query, int limit) {
        return search(query, limit, 1, false);
    }

    public List<NewsItemDto> search(String query, int limit, int page, boolean randomize) {
        SearchKey key = new SearchKey(normalize(query), Math.max(1, limit), Math.max(1, page), randomize);
        Instant now = Instant.now();
        CacheEntry cached = cache.get(key);
        if (cached != null && Duration.between(cached.createdAt(), now).toSeconds()
                < Math.max(1, properties.getNewsSearchTtlSeconds())) return cached.items();
        List<NewsItemDto> fetched = List.copyOf(newsProvider.search(query, key.limit(), key.page(), key.randomize()));
        return mutationCoordinator.execute(() -> {
            CacheEntry refreshed = cache.get(key);
            if (refreshed != null && Duration.between(refreshed.createdAt(), Instant.now()).toSeconds()
                    < Math.max(1, properties.getNewsSearchTtlSeconds())) return refreshed.items();
            List<NewsItemDto> loaded = List.copyOf(preparationService.prepare(fetched));
            Instant loadedAt = Instant.now();
            cache.put(key, new CacheEntry(loaded, loadedAt));
            if (cache.size() > 256) cache.entrySet().removeIf(entry -> Duration.between(
                    entry.getValue().createdAt(), loadedAt).toSeconds() >= properties.getNewsSearchTtlSeconds());
            return loaded;
        });
    }

    public void clear() { cache.clear(); }
    private String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }
    private record SearchKey(String query, int limit, int page, boolean randomize) { }
    private record CacheEntry(List<NewsItemDto> items, Instant createdAt) { }
}
