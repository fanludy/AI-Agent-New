package com.example.newsagent.recommendation;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public record MultiRecallResult(
        List<CandidateNews> candidates,
        Map<RecallSource, ChannelResult> channelResults,
        List<String> recentInterests,
        MultiRecallStatus status,
        RecallFailureStage failureStage,
        String failureType,
        String failureMessage,
        long totalLatencyMs,
        String traceId,
        RecallTrigger trigger,
        String parentRunId,
        RecallTraceData traceData
) {
    public MultiRecallResult(List<CandidateNews> candidates,
                             Map<RecallSource, ChannelResult> channelResults,
                             List<String> recentInterests, MultiRecallStatus status,
                             RecallFailureStage failureStage, String failureType,
                             String failureMessage, long totalLatencyMs) {
        this(candidates, channelResults, recentInterests, status, failureStage, failureType,
                failureMessage, totalLatencyMs, "", RecallTrigger.PAGE_REFRESH, "", RecallTraceData.empty());
    }

    public MultiRecallResult {
        candidates = candidates == null ? List.of() : List.copyOf(candidates);
        channelResults = channelResults == null ? Map.of() : Map.copyOf(channelResults);
        recentInterests = recentInterests == null ? List.of() : List.copyOf(recentInterests);
        status = status == null ? MultiRecallStatus.ERROR : status;
        failureStage = failureStage == null ? RecallFailureStage.NONE : failureStage;
        failureType = failureType == null ? "" : failureType;
        failureMessage = failureMessage == null ? "" : failureMessage;
        traceId = traceId == null ? "" : traceId;
        trigger = trigger == null ? RecallTrigger.PAGE_REFRESH : trigger;
        parentRunId = parentRunId == null ? "" : parentRunId;
        traceData = traceData == null ? RecallTraceData.empty() : traceData;
    }

    public Map<RecallSource, Integer> channelCounts() {
        Map<RecallSource, Integer> counts = new EnumMap<>(RecallSource.class);
        channelResults.forEach((source, result) -> counts.put(source, result.candidates().size()));
        return Map.copyOf(counts);
    }

    public List<RecallSource> failedChannels() {
        return channelResults.entrySet().stream()
                .filter(entry -> !entry.getValue().executionSucceeded())
                .map(Map.Entry::getKey)
                .toList();
    }

    public boolean executionSuccess() {
        return status != MultiRecallStatus.ERROR;
    }
}
