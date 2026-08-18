package com.example.newsagent.recommendation;

import com.example.newsagent.config.AppProperties;
import com.example.newsagent.dto.NewsItemDto;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** 将最多 Top-6 个性化候选放在头部，再用去重后的普通新闻流补齐。 */
@Component
public class NewsFeedComposer {
    private final AppProperties.Recall properties;

    public NewsFeedComposer(AppProperties appProperties) {
        this.properties = appProperties.getRecommendation().getRecall();
    }

    public List<NewsItemDto> compose(List<CandidateNews> personalized, List<NewsItemDto> naturalFeed) {
        int headSize = Math.max(1, properties.getPersonalizedHeadSize());
        int feedSize = Math.max(headSize, properties.getFeedSize());
        List<NewsItemDto> result = new ArrayList<>();
        Set<String> keys = new LinkedHashSet<>();
        for (CandidateNews candidate : personalized == null ? List.<CandidateNews>of() : personalized) {
            if (candidate == null || candidate.news() == null || result.size() >= headSize) break;
            append(result, keys, candidate.news());
        }
        for (NewsItemDto item : naturalFeed == null ? List.<NewsItemDto>of() : naturalFeed) {
            if (result.size() >= feedSize) break;
            append(result, keys, item);
        }
        return List.copyOf(result);
    }

    private void append(List<NewsItemDto> result, Set<String> keys, NewsItemDto item) {
        if (item == null) return;
        String key = CandidateMerger.normalizeUrl(item.url());
        if (key.isBlank()) key = CandidateMerger.normalizeTitle(item.title());
        if (!key.isBlank() && keys.add(key)) result.add(item);
    }
}
