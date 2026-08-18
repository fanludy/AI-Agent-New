package com.example.newsagent.agent;

import com.example.newsagent.client.LlmClient;
import com.example.newsagent.config.AppProperties;
import com.example.newsagent.repository.AgentTraceRepository;
import com.example.newsagent.service.RecommendationService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class AgentOrchestratorStatusTest {
    private final ObjectMapper mapper = new ObjectMapper();
    private final AgentOrchestrator orchestrator = new AgentOrchestrator(
            mock(ToolRegistry.class), mock(LlmClient.class), mock(AgentTraceRepository.class),
            mock(RecommendationService.class), new AppProperties(), mapper);

    @Test
    void explicitExecutionFailureCannotBeRecordedAsTraceSuccess() {
        var allChannelsFailed = mapper.createObjectNode().put("status", "no_match")
                .put("executionSuccess", false);

        assertThat(orchestrator.toolExecutionSucceeded(allChannelsFailed)).isFalse();
    }

    @Test
    void genuineNoMatchAndPartialSuccessAreSuccessfulToolExecutions() {
        assertThat(orchestrator.toolExecutionSucceeded(
                mapper.createObjectNode().put("status", "no_match"))).isTrue();
        assertThat(orchestrator.toolExecutionSucceeded(
                mapper.createObjectNode().put("status", "partial_success")
                        .put("executionSuccess", true))).isTrue();
        assertThat(orchestrator.toolExecutionSucceeded(
                mapper.createObjectNode().put("status", "error"))).isFalse();
    }
}
