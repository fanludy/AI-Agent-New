package com.example.newsagent.service;

import com.example.newsagent.dto.NewsItemDto;
import com.example.newsagent.entity.Preference;
import com.example.newsagent.repository.PreferenceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
public class PreferenceService {
    private final PreferenceRepository repository;
    private final SemanticTagService semanticTagService;

    public PreferenceService(PreferenceRepository repository, SemanticTagService semanticTagService) {
        this.repository = repository;
        this.semanticTagService = semanticTagService;
    }

    @Transactional
    public String block(Long userId, String keyword, String broadCategory) {
        return block(userId, keyword, broadCategory, "", "");
    }

    @Transactional
    public String block(Long userId, String keyword, String broadCategory, String title, String description) {
        String category = broadCategory == null ? "" : broadCategory.trim();
        String canonical = semanticTagService.canonicalTag(keyword, category, title, description);
        String storedKeyword = canonical.isBlank() ? category : canonical;
        if (storedKeyword.isBlank()) throw new IllegalArgumentException("兴趣标签不能为空");
        Preference preference = repository.findByUserIdAndKeywordIgnoreCase(userId, storedKeyword)
                .orElseGet(() -> new Preference(userId, storedKeyword, category, true));
        preference.update(category.isBlank() ? "未分类" : category, true);
        repository.save(preference);
        return storedKeyword;
    }

    public List<Preference> blocked(Long userId) {
        return repository.findAllByUserIdAndBlockedTrueOrderByLastUpdatedDesc(userId);
    }

    public boolean isBlocked(Long userId, NewsItemDto item) {
        return isBlocked(item, blocked(userId));
    }

    public List<NewsItemDto> filterAllowed(Long userId, List<NewsItemDto> items) {
        List<Preference> blocked = blocked(userId);
        if (blocked.isEmpty()) return items;
        return items.stream().filter(item -> !isBlocked(item, blocked)).toList();
    }

    private boolean isBlocked(NewsItemDto item, List<Preference> blocked) {
        String searchable = (safe(item.title()) + " " + safe(item.description()) + " "
                + safe(item.semanticTag()) + " " + safe(item.broadCategory())).toLowerCase(Locale.ROOT);
        return blocked.stream().map(Preference::getKeyword).filter(keyword -> keyword != null && !keyword.isBlank())
                .map(keyword -> keyword.toLowerCase(Locale.ROOT)).anyMatch(searchable::contains);
    }

    private String safe(String value) { return value == null ? "" : value; }

    @Transactional
    public void clear(Long userId) { repository.deleteAllByUserId(userId); }
}
