package com.example.newsagent.recommendation;

import com.example.newsagent.config.AppProperties;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Comparator;
import java.util.List;

@Component
public class CandidateRanker {
    private final AppProperties.Recall properties;

    public CandidateRanker(AppProperties appProperties) {
        this.properties = appProperties.getRecommendation().getRecall();
    }

    public List<CandidateNews> rank(RecallContext context, List<CandidateNews> candidates) {
        for (CandidateNews candidate : candidates) {
            double freshness = freshness(context, candidate);
            candidate.freshnessScore(freshness);
            double score = candidate.sourceScores().getOrDefault(RecallSource.RECENT_INTEREST, 0.0)
                    * properties.getRecentInterestWeight();
            score += candidate.sourceScores().getOrDefault(RecallSource.SEMANTIC, 0.0)
                    * properties.getSemanticWeight();
            score += candidate.sourceScores().getOrDefault(RecallSource.EXPLORATION, 0.0)
                    * properties.getExplorationWeight();
            score += candidate.sourceScores().getOrDefault(RecallSource.HOT_FRESH, 0.0)
                    * properties.getHotFreshWeight();
            score += freshness * properties.getFreshnessWeight();
            score += Math.max(0, candidate.recallSources().size() - 1) * properties.getMultiHitBonus();
            double exposure = context.exposurePenalties().getOrDefault(
                    CandidateMerger.normalizeUrl(candidate.news().url()), 0.0);
            candidate.exposurePenalty(exposure);
            score -= exposure * properties.getExposurePenaltyWeight();
            candidate.finalScore(score);
        }
        return candidates.stream().sorted(Comparator.comparingDouble((CandidateNews candidate) -> candidate.finalScore()).reversed()
                .thenComparing(candidate -> candidate.news().publishTime(), Comparator.nullsLast(Comparator.reverseOrder())))
                .filter(candidate -> candidate.finalScore() >= properties.getMinPersonalizedScore())
                .limit(Math.max(properties.getPersonalizedHeadSize(), properties.getCandidateLimit())).toList();
    }

    private double freshness(RecallContext context, CandidateNews candidate) {
        if (candidate.news().publishTime() == null) return 0.25;
        double hours = Math.max(0.0, Duration.between(candidate.news().publishTime(), context.now()).toMinutes() / 60.0);
        return Math.pow(0.5, hours / Math.max(1.0, properties.getHotFreshHalfLifeHours()));
    }
}
