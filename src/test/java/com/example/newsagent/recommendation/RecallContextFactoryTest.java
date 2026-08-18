package com.example.newsagent.recommendation;

import com.example.newsagent.config.AppProperties;
import com.example.newsagent.entity.KnowledgeMemory;
import com.example.newsagent.entity.Preference;
import com.example.newsagent.repository.KnowledgeMemoryRepository;
import com.example.newsagent.repository.PreferenceRepository;
import com.example.newsagent.service.SemanticTagService;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class RecallContextFactoryTest {
    @Test
    void preloadsPreferencesOnceAndBuildsInterestAndProfile() {
        KnowledgeMemoryRepository memories = mock(KnowledgeMemoryRepository.class);
        PreferenceRepository preferences = mock(PreferenceRepository.class);
        SemanticTagService tags = mock(SemanticTagService.class);
        KnowledgeMemory memory = new KnowledgeMemory(7L, "AI Agent 新闻", "AI Agent", "科技",
                "智能体工具调用", List.of(1.0, 0.0), "https://example.test/read", "CLEAN");
        when(memories.findTop20ByUserIdOrderByTimestampDesc(7L)).thenReturn(List.of(memory));
        when(preferences.findAllByUserIdAndBlockedTrueOrderByLastUpdatedDesc(7L))
                .thenReturn(List.of(new Preference(7L, "广告", "科技", true)));
        when(tags.canonicalTag(anyString(), anyString(), anyString(), anyString())).thenReturn("AI Agent");

        AppProperties properties = new AppProperties();
        RecallContext context = new RecallContextFactory(memories, preferences, tags,
                new RecommendationExposureTracker(properties), properties)
                .create(7L, "科技", List.of());

        assertThat(context.recentInterestScores()).containsKey("AI Agent");
        assertThat(context.userProfileVector()).hasSize(2);
        assertThat(context.selectedCategory()).isEqualTo("科技");
        assertThat(context.recentlySeenUrls()).contains("https://example.test/read");
        verify(memories, times(1)).findTop20ByUserIdOrderByTimestampDesc(7L);
        verify(preferences, times(1)).findAllByUserIdAndBlockedTrueOrderByLastUpdatedDesc(7L);
    }
}
