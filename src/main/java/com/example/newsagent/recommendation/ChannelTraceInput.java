package com.example.newsagent.recommendation;

import java.util.List;

public record ChannelTraceInput(
        String inputType,
        List<TraceSignal> signals,
        int historyVectorCount,
        int candidatePoolSize,
        String topicSource,
        String emptyReason
) {
    public ChannelTraceInput {
        inputType = inputType == null ? "" : inputType;
        signals = signals == null ? List.of() : List.copyOf(signals);
        topicSource = topicSource == null ? "NONE" : topicSource;
        emptyReason = emptyReason == null ? "" : emptyReason;
    }

    public record TraceSignal(String label, String broadCategory, double weight) { }
}
