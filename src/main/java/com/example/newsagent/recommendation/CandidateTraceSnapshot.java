package com.example.newsagent.recommendation;

import java.util.List;
import java.util.Set;
import java.time.LocalDateTime;

public record CandidateTraceSnapshot(
        String candidateId,
        String title,
        String url,
        String broadCategory,
        String semanticTag,
        LocalDateTime publishTime,
        double providerRankScore,
        Set<RecallSource> recallSources,
        double recentScore,
        double semanticScore,
        double explorationScore,
        double hotFreshScore,
        double freshnessScore,
        double multiHitBonus,
        double exposurePenalty,
        double finalScore,
        List<String> matchedInterestTags,
        List<String> signalReasons,
        boolean filtered,
        String filterReason
) {
    public CandidateTraceSnapshot {
        recallSources = recallSources == null ? Set.of() : Set.copyOf(recallSources);
        matchedInterestTags = matchedInterestTags == null ? List.of() : List.copyOf(matchedInterestTags);
        signalReasons = signalReasons == null ? List.of() : List.copyOf(signalReasons);
        filterReason = filterReason == null ? "" : filterReason;
    }
}
