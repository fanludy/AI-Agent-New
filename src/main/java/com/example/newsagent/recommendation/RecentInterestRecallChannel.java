package com.example.newsagent.recommendation;

import com.example.newsagent.config.AppProperties;
import com.example.newsagent.dto.NewsItemDto;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** 在当前分类候选池内按真实阅读形成的近期细粒度兴趣召回新闻。 */
@Component
public class RecentInterestRecallChannel implements RecallChannel {
    private final CandidateMerger merger;
    private final AppProperties.Recall properties;

    public RecentInterestRecallChannel(CandidateMerger merger, AppProperties appProperties) {
        this.merger = merger;
        this.properties = appProperties.getRecommendation().getRecall();
    }

    @Override public RecallSource source() { return RecallSource.RECENT_INTEREST; }

    @Override
    public List<CandidateNews> recall(RecallContext context) {
        if (context.recentInterestScores().isEmpty() || context.currentNewsPool().isEmpty()) return List.of();
        List<CandidateNews> candidates = new ArrayList<>();
        for (NewsItemDto news : context.currentNewsPool()) {
            if (!context.matchesSelectedCategory(news)) continue;
            for (Map.Entry<String, Double> interest : context.recentInterestScores().entrySet()) {
                double contentMatch = match(news, interest.getKey());
                if (contentMatch <= 0.0) continue;
                double score = 0.78 * clamp(interest.getValue()) + 0.22 * contentMatch;
                candidates.add(CandidateNews.recalled(news, source(), score, interest.getKey()));
            }
        }
        return merger.merge(candidates).stream()
                .sorted((left, right) -> Double.compare(
                        right.sourceScores().getOrDefault(source(), 0.0),
                        left.sourceScores().getOrDefault(source(), 0.0)))
                .limit(Math.max(1, properties.getRecentRecallLimit())).toList();
    }

    @Override
    public ChannelTraceInput traceInput(RecallContext context, List<CandidateNews> candidates) {
        List<ChannelTraceInput.TraceSignal> signals = context.interestProfiles().stream()
                .map(item -> new ChannelTraceInput.TraceSignal(
                        item.tag(), item.broadCategory(), item.finalWeight())).toList();
        String reason = "";
        if (signals.isEmpty()) reason = "当前分类没有真实阅读形成的近期兴趣";
        else if (context.currentNewsPool().isEmpty()) reason = "当前新闻候选池为空";
        else if (candidates == null || candidates.isEmpty()) reason = "候选池没有匹配近期兴趣标签的新闻";
        return new ChannelTraceInput("RECENT_INTEREST_TAGS", signals, 0,
                context.currentNewsPool().size(), "NONE", reason);
    }

    private double match(NewsItemDto news, String interest) {
        String needle = normalized(interest);
        if (needle.isBlank()) return 0.0;
        String tag = normalized(news.semanticTag());
        if (tag.equals(needle)) return 1.0;
        if (!tag.isBlank() && (tag.contains(needle) || needle.contains(tag))) {
            return 0.92;
        }
        if (normalized(news.title()).contains(needle)) return 0.84;
        if (normalized(news.description()).contains(needle)) return 0.68;
        return 0.0;
    }

    private String normalized(String value) {
        return value == null ? "" : value.toLowerCase(Locale.ROOT).replaceAll("[\\s\\p{P}]+", "");
    }

    private double clamp(double value) { return Math.max(0.0, Math.min(1.0, value)); }
}
