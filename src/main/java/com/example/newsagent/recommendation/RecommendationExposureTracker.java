package com.example.newsagent.recommendation;

import com.example.newsagent.config.AppProperties;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** 轻量内存曝光窗口：只用于刷新轮换，不把“展示”误当作用户兴趣。 */
@Component
public class RecommendationExposureTracker {
    private final AppProperties.Recall properties;
    private final ConcurrentHashMap<ExposureKey, ConcurrentHashMap<String, Instant>> exposures =
            new ConcurrentHashMap<>();

    public RecommendationExposureTracker(AppProperties appProperties) {
        this.properties = appProperties.getRecommendation().getRecall();
    }

    public Map<String, Double> penalties(Long userId, String category, Instant now) {
        ExposureKey key = new ExposureKey(userId, category);
        Map<String, Instant> values = exposures.get(key);
        if (values == null || values.isEmpty()) return Map.of();
        long windowMinutes = Math.max(1, properties.getExposureWindowMinutes());
        Map<String, Double> result = new LinkedHashMap<>();
        values.forEach((url, shownAt) -> {
            long ageMinutes = Math.max(0, Duration.between(shownAt, now).toMinutes());
            if (ageMinutes < windowMinutes) {
                result.put(url, 1.0 - ageMinutes / (double) windowMinutes);
            }
        });
        values.entrySet().removeIf(entry -> Duration.between(entry.getValue(), now).toMinutes() >= windowMinutes);
        return Map.copyOf(result);
    }

    public void record(Long userId, String category, List<CandidateNews> shown, Instant now) {
        if (shown == null || shown.isEmpty()) return;
        ExposureKey key = new ExposureKey(userId, category);
        ConcurrentHashMap<String, Instant> values = exposures.computeIfAbsent(key,
                ignored -> new ConcurrentHashMap<>());
        shown.forEach(candidate -> {
            String normalized = CandidateMerger.normalizeUrl(candidate.news().url());
            if (!normalized.isBlank()) values.put(normalized, now);
        });
        if (values.size() > 100) {
            values.entrySet().stream().sorted(Map.Entry.comparingByValue()).limit(values.size() - 100)
                    .map(Map.Entry::getKey).toList().forEach(values::remove);
        }
    }

    public void clear() { exposures.clear(); }

    private record ExposureKey(Long userId, String category) { }
}
