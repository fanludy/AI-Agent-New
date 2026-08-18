package com.example.newsagent.recommendation;

import com.example.newsagent.config.AppProperties;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class RecentlyReadFilter {
    private final AppProperties.Recall properties;

    public RecentlyReadFilter(AppProperties appProperties) {
        this.properties = appProperties.getRecommendation().getRecall();
    }

    public List<CandidateNews> filter(RecallContext context, List<CandidateNews> candidates) {
        if (!properties.isFilterRecentlyRead() || context.recentlySeenUrls().isEmpty()) return candidates;
        return candidates.stream().filter(candidate -> !context.recentlySeenUrls()
                .contains(CandidateMerger.normalizeUrl(candidate.news().url()))).toList();
    }
}
