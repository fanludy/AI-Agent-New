package com.example.newsagent.recommendation;

import java.util.List;
import java.util.Map;

public record RecallTraceData(
        int currentPoolSize,
        int mergedCount,
        int blockedFilteredCount,
        int recentReadFilteredCount,
        int recentlyReadUrlCount,
        int historyVectorCount,
        List<InterestProfileEntry> interests,
        List<String> blockedKeywords,
        Map<RecallSource, ChannelTraceInput> channelInputs,
        List<CandidateTraceSnapshot> candidates
) {
    public RecallTraceData {
        interests = interests == null ? List.of() : List.copyOf(interests);
        blockedKeywords = blockedKeywords == null ? List.of() : List.copyOf(blockedKeywords);
        channelInputs = channelInputs == null ? Map.of() : Map.copyOf(channelInputs);
        candidates = candidates == null ? List.of() : List.copyOf(candidates);
    }

    public static RecallTraceData empty() {
        return new RecallTraceData(0, 0, 0, 0, 0, 0, List.of(), List.of(), Map.of(), List.of());
    }
}
