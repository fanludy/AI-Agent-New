package com.example.newsagent.recommendation;

import com.example.newsagent.dto.NewsItemDto;
import com.example.newsagent.entity.Preference;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;

@Component
public class PreferenceFilter {
    public List<CandidateNews> filter(RecallContext context, List<CandidateNews> candidates) {
        List<Preference> blocked = context.blockedPreferences();
        if (blocked.isEmpty()) return candidates;
        return candidates.stream().filter(candidate -> allowed(candidate.news(), blocked)).toList();
    }

    public List<NewsItemDto> filterNews(RecallContext context, List<NewsItemDto> news) {
        if (context.blockedPreferences().isEmpty()) return news;
        return news.stream().filter(item -> allowed(item, context.blockedPreferences())).toList();
    }

    private boolean allowed(NewsItemDto news, List<Preference> blocked) {
        String searchable = safe(news.title()) + " " + safe(news.description()) + " "
                + safe(news.semanticTag()) + " " + safe(news.broadCategory());
        String normalized = searchable.toLowerCase(Locale.ROOT);
        return blocked.stream().noneMatch(preference -> matches(normalized, preference));
    }

    private boolean matches(String text, Preference preference) {
        String keyword = safe(preference.getKeyword()).toLowerCase(Locale.ROOT).trim();
        String category = safe(preference.getBroadCategory()).toLowerCase(Locale.ROOT).trim();
        return (!keyword.isBlank() && text.contains(keyword))
                || (!category.isBlank() && category.equals(keyword) && text.contains(category));
    }

    private String safe(String value) { return value == null ? "" : value; }
}
