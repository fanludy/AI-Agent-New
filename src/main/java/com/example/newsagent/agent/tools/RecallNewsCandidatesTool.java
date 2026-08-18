package com.example.newsagent.agent.tools;

import com.example.newsagent.agent.AgentContext;
import com.example.newsagent.agent.AgentTool;
import com.example.newsagent.dto.NewsItemDto;
import com.example.newsagent.recommendation.CandidateNews;
import com.example.newsagent.recommendation.MultiChannelRecallService;
import com.example.newsagent.recommendation.MultiRecallResult;
import com.example.newsagent.recommendation.RecallSource;
import com.example.newsagent.recommendation.RecallTrigger;
import com.example.newsagent.service.RecommendationTraceService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.LinkedHashMap;
import java.util.Map;

@Component
@Order(3)
public class RecallNewsCandidatesTool implements AgentTool {
    public static final String STATE_RECALL_RESULT = "multiRecallToolResult";
    public static final String STATE_CANDIDATE_NEWS = "candidateNewsById";
    public static final String STATE_CANDIDATE_METADATA = "candidateMetadataById";
    public static final String STATE_SELECTED_CANDIDATE = "selectedCandidate";
    private final MultiChannelRecallService recallService;
    private final ObjectMapper mapper;
    private final RecommendationTraceService traceService;

    @Autowired
    public RecallNewsCandidatesTool(MultiChannelRecallService recallService, ObjectMapper mapper,
                                    RecommendationTraceService traceService) {
        this.recallService = recallService;
        this.mapper = mapper;
        this.traceService = traceService;
    }

    public RecallNewsCandidatesTool(MultiChannelRecallService recallService, ObjectMapper mapper) {
        this(recallService, mapper, null);
    }

    @Override public String getName() { return "RecallNewsCandidates"; }
    @Override public String getDescription() {
        return "基于近期兴趣、用户语义向量、探索主题和热点新鲜度四路并行召回真实新闻候选，并完成统一过滤、排序和多样性重排。";
    }
    @Override public JsonNode getParametersSchema() {
        return mapper.createObjectNode().put("type", "object").set("properties", mapper.createObjectNode());
    }

    @Override
    public JsonNode execute(AgentContext context, JsonNode arguments) {
        Object cached = context.state().get(STATE_RECALL_RESULT);
        if (cached instanceof ObjectNode cachedResult) {
            ObjectNode reused = cachedResult.deepCopy();
            reused.put("reused", true);
            return reused;
        }
        RecallTrigger trigger = "SCHEDULED".equalsIgnoreCase(context.trigger())
                ? RecallTrigger.AGENT_SCHEDULED : RecallTrigger.AGENT_MANUAL;
        MultiRecallResult primaryRecall = recallService.recall(context.userId(), "全部", 1,
                false, trigger, context.runId());
        // 兼容只实现旧单参数入口的替身/扩展；生产 MultiChannelRecallService 始终返回非 null。
        final MultiRecallResult recalled = primaryRecall == null
                ? recallService.recall(context.userId()) : primaryRecall;
        if (traceService != null) traceService.recordAgentSafely(context.userId(), "全部", recalled);
        Map<String, NewsItemDto> newsById = new LinkedHashMap<>();
        Map<String, CandidateNews> metadataById = new LinkedHashMap<>();
        ObjectNode result = mapper.createObjectNode()
                .put("status", recalled.status().wireValue())
                .put("executionSuccess", recalled.executionSuccess())
                .put("selectedCategory", "全部")
                .put("traceId", recalled.traceId())
                .put("trigger", recalled.trigger().name())
                .put("reused", false)
                .put("count", recalled.candidates().size())
                .put("totalLatencyMs", recalled.totalLatencyMs())
                .put("failureStage", recalled.failureStage().name())
                .put("failureType", recalled.failureType())
                .put("failureMessage", recalled.failureMessage());
        ObjectNode counts = result.putObject("channelCounts");
        for (RecallSource source : RecallSource.values()) {
            counts.put(source.name(), recalled.channelCounts().getOrDefault(source, 0));
        }
        ArrayNode failed = result.putArray("failedChannels");
        ArrayNode failedNames = result.putArray("failedChannelNames");
        recalled.failedChannels().forEach(source -> {
            var channel = recalled.channelResults().get(source);
            ObjectNode failure = failed.addObject().put("source", source.name());
            if (channel != null) failure.put("status", channel.status().name())
                    .put("latencyMs", channel.latencyMs())
                    .put("failureType", channel.failureType())
                    .put("failureMessage", channel.failureMessage());
            failedNames.add(source.name());
        });
        ArrayNode channelResults = result.putArray("channelResults");
        recalled.channelResults().forEach((source, channel) -> channelResults.addObject()
                .put("source", source.name())
                .put("status", channel.status().name())
                .put("count", channel.candidates().size())
                .put("latencyMs", channel.latencyMs())
                .put("failureType", channel.failureType())
                .put("failureMessage", channel.failureMessage()));
        ArrayNode recent = result.putArray("recentInterests");
        recalled.recentInterests().forEach(recent::add);
        ArrayNode candidates = result.putArray("candidates");
        for (CandidateNews candidate : recalled.candidates()) {
            newsById.put(candidate.candidateId(), candidate.news());
            metadataById.put(candidate.candidateId(), candidate);
            ObjectNode node = candidates.addObject()
                    .put("candidateId", candidate.candidateId())
                    .put("title", candidate.news().title())
                    .put("description", candidate.news().description())
                    .put("url", candidate.news().url())
                    .put("broadCategory", candidate.news().broadCategory())
                    .put("semanticTag", candidate.news().semanticTag())
                    .put("finalScore", round(candidate.finalScore()));
            ArrayNode sources = node.putArray("recallSources");
            candidate.recallSources().forEach(source -> sources.add(source.name()));
            ArrayNode interests = node.putArray("matchedInterests");
            candidate.matchedInterests().forEach(interests::add);
            ObjectNode breakdown = node.putObject("scoreBreakdown");
            candidate.sourceScores().forEach((source, score) -> breakdown.put(source.name(), round(score)));
            breakdown.put("FRESHNESS", round(candidate.freshnessScore()));
            breakdown.put("EXPOSURE_PENALTY", round(candidate.exposurePenalty()));
        }
        context.state().put(STATE_CANDIDATE_NEWS, Map.copyOf(newsById));
        context.state().put(STATE_CANDIDATE_METADATA, Map.copyOf(metadataById));
        context.state().put(STATE_RECALL_RESULT, result.deepCopy());
        return result;
    }

    private double round(double value) { return Math.round(value * 10_000.0) / 10_000.0; }
}
