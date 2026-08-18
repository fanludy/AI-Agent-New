package com.example.newsagent.recommendation;

import com.example.newsagent.config.AppProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Component
public class DiversityReranker {
    private final AppProperties.Recall properties;

    public DiversityReranker(AppProperties appProperties) {
        this.properties = appProperties.getRecommendation().getRecall();
    }

    public List<CandidateNews> rerank(RecallContext context, List<CandidateNews> ranked) {
        int limit = Math.max(1, properties.getPersonalizedHeadSize());
        Map<String, Integer> tagCounts = new HashMap<>();
        Map<String, Integer> categoryCounts = new HashMap<>();
        List<CandidateNews> selected = new ArrayList<>();
        for (CandidateNews candidate : ranked) {
            String tag = normalized(candidate.news().semanticTag());
            String category = normalized(candidate.news().broadCategory());
            if (!tag.isBlank() && tagCounts.getOrDefault(tag, 0) >= properties.getMaxPerSemanticTag()) continue;
            if ("全部".equals(context.selectedCategory()) && !category.isBlank()
                    && categoryCounts.getOrDefault(category, 0) >= properties.getMaxPerBroadCategory()) continue;
            selected.add(candidate);
            if (!tag.isBlank()) tagCounts.merge(tag, 1, Integer::sum);
            if (!category.isBlank()) categoryCounts.merge(category, 1, Integer::sum);
            if (selected.size() >= limit) break;
        }
        return List.copyOf(selected);
    }

    private String normalized(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }
}
