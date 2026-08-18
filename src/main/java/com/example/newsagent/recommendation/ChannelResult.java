package com.example.newsagent.recommendation;

import java.util.List;

public record ChannelResult(
        RecallSource source,
        ChannelStatus status,
        List<CandidateNews> candidates,
        long latencyMs,
        String failureType,
        String failureMessage
) {
    public ChannelResult {
        candidates = candidates == null ? List.of() : List.copyOf(candidates);
        failureType = failureType == null ? "" : failureType;
        failureMessage = failureMessage == null ? "" : failureMessage;
    }

    public static ChannelResult completed(RecallSource source, List<CandidateNews> candidates, long latencyMs) {
        List<CandidateNews> safeCandidates = candidates == null ? List.of() : candidates;
        ChannelStatus status = safeCandidates.isEmpty() ? ChannelStatus.EMPTY : ChannelStatus.SUCCESS;
        return new ChannelResult(source, status, safeCandidates, latencyMs, "", "");
    }

    public static ChannelResult failed(RecallSource source, long latencyMs, Throwable failure) {
        Throwable root = rootCause(failure);
        return new ChannelResult(source, ChannelStatus.FAILED, List.of(), latencyMs,
                root.getClass().getSimpleName(), safeMessage(root));
    }

    public static ChannelResult timeout(RecallSource source, long latencyMs, String message) {
        return new ChannelResult(source, ChannelStatus.TIMEOUT, List.of(), latencyMs,
                "TimeoutException", message);
    }

    public boolean executionSucceeded() {
        return status == ChannelStatus.SUCCESS || status == ChannelStatus.EMPTY;
    }

    private static Throwable rootCause(Throwable failure) {
        Throwable current = failure == null ? new IllegalStateException("未知通道异常") : failure;
        while (current.getCause() != null && current.getCause() != current) current = current.getCause();
        return current;
    }

    private static String safeMessage(Throwable failure) {
        String message = failure.getMessage();
        return message == null || message.isBlank() ? failure.getClass().getName() : message;
    }
}
