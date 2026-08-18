package com.example.newsagent.agent.tools;

import com.example.newsagent.agent.AgentContext;
import com.example.newsagent.agent.AgentPolicyService;
import com.example.newsagent.dto.NewsItemDto;
import com.example.newsagent.entity.WebNotification;
import com.example.newsagent.service.NotificationService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class SendNotificationToolTest {
    @Test
    void rejectsCandidateIdThatWasNotProducedInThisRun() {
        AgentPolicyService policy = mock(AgentPolicyService.class);
        NotificationService notifications = mock(NotificationService.class);
        ObjectMapper mapper = new ObjectMapper();
        SendNotificationTool tool = new SendNotificationTool(policy, notifications, mapper);
        AgentContext context = new AgentContext(1L, "run", "TEST");
        context.state().put(RecallNewsCandidatesTool.STATE_CANDIDATE_NEWS, Map.of());

        var result = tool.execute(context, mapper.createObjectNode().put("candidateId", "tampered"));

        assertThat(result.path("status").asText()).isEqualTo("error");
        verifyNoInteractions(policy, notifications);
    }

    @Test
    void sendsServerSideCandidateWithoutAcceptingModelSuppliedUrl() {
        AgentPolicyService policy = mock(AgentPolicyService.class);
        NotificationService notifications = mock(NotificationService.class);
        when(policy.check(1L)).thenReturn(new AgentPolicyService.PolicyDecision(true, "允许"));
        when(policy.properties()).thenReturn(new com.example.newsagent.config.AppProperties.Policy());
        when(notifications.create(anyLong(), anyString(), anyString(), anyString()))
                .thenReturn(new WebNotification(1L, "真实标题", "真实摘要", "https://example.test/real"));
        ObjectMapper mapper = new ObjectMapper();
        SendNotificationTool tool = new SendNotificationTool(policy, notifications, mapper);
        NewsItemDto news = new NewsItemDto("真实标题", "真实摘要", "", "科技", "AI Agent",
                "https://example.test/real", "测试", LocalDateTime.now(), "REMOTE_DESCRIPTION");
        AgentContext context = new AgentContext(1L, "run", "TEST");
        context.state().put(RecallNewsCandidatesTool.STATE_CANDIDATE_NEWS, Map.of("safe-id", news));

        var result = tool.execute(context, mapper.createObjectNode().put("candidateId", "safe-id")
                .put("url", "https://attacker.test/fake"));

        assertThat(result.path("status").asText()).isEqualTo("success");
        verify(notifications).create(1L, "真实标题", "真实摘要", "https://example.test/real");
    }
}
