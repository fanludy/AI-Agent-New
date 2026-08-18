package com.example.newsagent.recommendation;

import com.example.newsagent.config.AppProperties;
import com.example.newsagent.dto.NewsItemDto;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Component
public class HotFreshRecallChannel implements RecallChannel {
    private final AppProperties.Recall properties;

    public HotFreshRecallChannel(AppProperties appProperties) {
        this.properties = appProperties.getRecommendation().getRecall();
    }

    @Override public RecallSource source() { return RecallSource.HOT_FRESH; }

    @Override
    public List<CandidateNews> recall(RecallContext context) {
        List<NewsItemDto> pool = context.currentNewsPool().stream()
                .filter(context::matchesSelectedCategory).toList();
        List<CandidateNews> result = new ArrayList<>();
        for (int rank = 0; rank < pool.size(); rank++) {
            NewsItemDto news = pool.get(rank);
            double age = news.publishTime() == null ? properties.getHotFreshHalfLifeHours()
                    : Math.max(0.0, Duration.between(news.publishTime(), context.now()).toMinutes() / 60.0);
            double freshness = Math.pow(0.5, age / Math.max(1.0, properties.getHotFreshHalfLifeHours()));
            double providerRank = 1.0 - rank / (double) Math.max(1, pool.size());
            result.add(CandidateNews.recalled(news, source(), 0.75 * freshness + 0.25 * providerRank, "热点新鲜度"));
        }
        return result.stream().sorted(Comparator.comparingDouble((CandidateNews candidate) ->
                        candidate.sourceScores().getOrDefault(source(), 0.0)).reversed())
                .limit(Math.max(1, properties.getHotFreshLimit())).toList();
    }

    @Override
    public ChannelTraceInput traceInput(RecallContext context, List<CandidateNews> candidates) {
        String reason = candidates == null || candidates.isEmpty()
                ? "当前分类没有可用于时效排序的候选新闻" : "";
        return new ChannelTraceInput("FRESHNESS_AND_PROVIDER_RANK", List.of(), 0,
                context.currentNewsPool().size(), "NONE", reason);
    }
}
