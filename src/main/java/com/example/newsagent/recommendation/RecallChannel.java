package com.example.newsagent.recommendation;

import java.util.List;

public interface RecallChannel {
    RecallSource source();
    List<CandidateNews> recall(RecallContext context);

    default ChannelTraceInput traceInput(RecallContext context, List<CandidateNews> candidates) {
        return new ChannelTraceInput("NONE", List.of(), 0,
                context == null ? 0 : context.currentNewsPool().size(), "NONE",
                candidates == null || candidates.isEmpty() ? "没有匹配候选" : "");
    }
}
