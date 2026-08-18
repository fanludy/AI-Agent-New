package com.example.newsagent.agent.tools;

import com.example.newsagent.agent.AgentContext;
import com.example.newsagent.dto.NewsItemDto;
import com.example.newsagent.recommendation.CandidateNews;
import com.example.newsagent.recommendation.ChannelResult;
import com.example.newsagent.recommendation.MultiChannelRecallService;
import com.example.newsagent.recommendation.MultiRecallResult;
import com.example.newsagent.recommendation.MultiRecallStatus;
import com.example.newsagent.recommendation.RecallFailureStage;
import com.example.newsagent.recommendation.RecallSource;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RecallNewsCandidatesToolTest {
    @Test
    void sameAgentRunReusesFirstRecallResult() {
        MultiChannelRecallService service = mock(MultiChannelRecallService.class);
        ObjectMapper mapper = new ObjectMapper();
        NewsItemDto news = new NewsItemDto("真实候选", "摘要", "", "科技", "AI Agent",
                "https://example.test/agent", "测试", LocalDateTime.now(), "REMOTE_DESCRIPTION");
        CandidateNews candidate = CandidateNews.recalled(news, RecallSource.HOT_FRESH, 0.9, "热点");
        candidate.candidateId("candidate-1");
        MultiRecallResult recalled = new MultiRecallResult(List.of(candidate),
                Map.of(RecallSource.HOT_FRESH,
                        ChannelResult.completed(RecallSource.HOT_FRESH, List.of(candidate), 8)),
                List.of("AI Agent"), MultiRecallStatus.SUCCESS, RecallFailureStage.NONE,
                "", "", 12);
        when(service.recall(9L)).thenReturn(recalled);
        RecallNewsCandidatesTool tool = new RecallNewsCandidatesTool(service, mapper);
        AgentContext context = new AgentContext(9L, "run-1", "manual");

        var first = tool.execute(context, mapper.createObjectNode());
        var second = tool.execute(context, mapper.createObjectNode());

        assertThat(first.path("status").asText()).isEqualTo("success");
        assertThat(first.path("reused").asBoolean()).isFalse();
        assertThat(second.path("reused").asBoolean()).isTrue();
        assertThat(second.path("candidates").get(0).path("candidateId").asText())
                .isEqualTo("candidate-1");
        verify(service, times(1)).recall(9L);
    }

    @Test
    void allFailedChannelsAreExposedAsErrorWithReasons() {
        MultiChannelRecallService service = mock(MultiChannelRecallService.class);
        ObjectMapper mapper = new ObjectMapper();
        Map<RecallSource, ChannelResult> failed = new java.util.EnumMap<>(RecallSource.class);
        for (RecallSource source : RecallSource.values()) {
            failed.put(source, ChannelResult.timeout(source, 1_000, "executor queue timeout"));
        }
        when(service.recall(9L)).thenReturn(new MultiRecallResult(List.of(), failed, List.of(),
                MultiRecallStatus.ERROR, RecallFailureStage.CHANNEL_EXECUTION,
                "ALL_CHANNELS_FAILED", "all timed out", 1_002));

        var output = new RecallNewsCandidatesTool(service, mapper)
                .execute(new AgentContext(9L, "run-2", "manual"), mapper.createObjectNode());

        assertThat(output.path("status").asText()).isEqualTo("error");
        assertThat(output.path("executionSuccess").asBoolean()).isFalse();
        assertThat(output.path("failedChannels").size()).isEqualTo(4);
        assertThat(output.path("failedChannels").get(0).path("failureType").asText())
                .isEqualTo("TimeoutException");
    }
}
