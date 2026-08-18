package com.example.newsagent.recommendation;

import com.example.newsagent.config.AppProperties;
import com.example.newsagent.rag.VectorUtils;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;

@Component
public class SemanticRecallChannel implements RecallChannel {
    private final CandidateVectorService vectorService;
    private final AppProperties.Recall properties;

    public SemanticRecallChannel(CandidateVectorService vectorService,
                                 AppProperties appProperties) {
        this.vectorService = vectorService;
        this.properties = appProperties.getRecommendation().getRecall();
    }

    @Override public RecallSource source() { return RecallSource.SEMANTIC; }

    @Override
    public List<CandidateNews> recall(RecallContext context) {
        if (context.userProfileVector().isEmpty()) return List.of();
        var cachedVectors = vectorService.cachedVectors(context.currentNewsPool());
        return context.currentNewsPool().stream()
                .filter(context::matchesSelectedCategory)
                .filter(news -> cachedVectors.containsKey(CandidateMerger.normalizeUrl(news.url())))
                .map(news -> CandidateNews.recalled(news, source(), VectorUtils.cosineSimilarity(
                                context.userProfileVector(),
                                cachedVectors.get(CandidateMerger.normalizeUrl(news.url()))),
                        "用户阅读向量"))
                .filter(candidate -> candidate.sourceScores().getOrDefault(source(), 0.0)
                        >= properties.getSemanticMinSimilarity())
                .sorted(Comparator.comparingDouble((CandidateNews candidate) ->
                        candidate.sourceScores().getOrDefault(source(), 0.0)).reversed())
                .limit(Math.max(1, properties.getSemanticTopK())).toList();
    }

    @Override
    public ChannelTraceInput traceInput(RecallContext context, List<CandidateNews> candidates) {
        List<ChannelTraceInput.TraceSignal> topics = context.interestProfiles().stream()
                .map(item -> new ChannelTraceInput.TraceSignal(
                        item.tag(), item.broadCategory(), item.finalWeight())).toList();
        int vectorCount = (int) context.recentMemories().stream()
                .filter(memory -> memory.getVector() != null && !memory.getVector().isEmpty()).count();
        String reason = "";
        if (context.userProfileVector().isEmpty()) reason = "没有可用的长期用户语义画像";
        else if (candidates == null || candidates.isEmpty()) reason = "候选向量未就绪或相似度未达到阈值";
        return new ChannelTraceInput("LONG_TERM_SEMANTIC_PROFILE", topics, vectorCount,
                context.currentNewsPool().size(), "NONE", reason);
    }
}
