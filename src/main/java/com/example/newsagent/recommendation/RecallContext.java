package com.example.newsagent.recommendation;

import com.example.newsagent.entity.KnowledgeMemory;
import com.example.newsagent.entity.Preference;
import com.example.newsagent.dto.NewsItemDto;
import com.example.newsagent.service.NewsService;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

public record RecallContext(
        Long userId,
        String selectedCategory,
        LocalDateTime now,
        List<KnowledgeMemory> recentMemories,
        List<Preference> blockedPreferences,
        Set<String> recentlySeenUrls,
        Map<String, Double> recentInterestScores,
        List<Double> userProfileVector,
        List<NewsItemDto> currentNewsPool,
        Map<String, Double> exposurePenalties,
        List<InterestProfileEntry> interestProfiles
) {
    public RecallContext(Long userId, String selectedCategory, LocalDateTime now,
                         List<KnowledgeMemory> recentMemories, List<Preference> blockedPreferences,
                         Set<String> recentlySeenUrls, Map<String, Double> recentInterestScores,
                         List<Double> userProfileVector, List<NewsItemDto> currentNewsPool,
                         Map<String, Double> exposurePenalties) {
        this(userId, selectedCategory, now, recentMemories, blockedPreferences, recentlySeenUrls,
                recentInterestScores, userProfileVector, currentNewsPool, exposurePenalties, List.of());
    }

    public RecallContext {
        interestProfiles = interestProfiles == null ? List.of() : List.copyOf(interestProfiles);
    }

    public boolean matchesSelectedCategory(NewsItemDto news) {
        return news != null && ("全部".equals(selectedCategory)
                || selectedCategory.equals(NewsService.normalizeCategory(news.broadCategory())));
    }
}
