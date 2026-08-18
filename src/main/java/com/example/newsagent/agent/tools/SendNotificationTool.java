package com.example.newsagent.agent.tools;

import com.example.newsagent.agent.AgentContext;
import com.example.newsagent.agent.AgentPolicyService;
import com.example.newsagent.agent.AgentTool;
import com.example.newsagent.dto.NewsItemDto;
import com.example.newsagent.entity.WebNotification;
import com.example.newsagent.service.NotificationService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Order(5)
public class SendNotificationTool implements AgentTool {
    private static final String STATE_SENT = "notificationSent";
    private final AgentPolicyService policyService;
    private final NotificationService notificationService;
    private final ObjectMapper mapper;

    public SendNotificationTool(AgentPolicyService policyService, NotificationService notificationService, ObjectMapper mapper) {
        this.policyService = policyService;
        this.notificationService = notificationService;
        this.mapper = mapper;
    }

    public String getName() { return "SendNotification"; }
    public String getDescription() { return "按 candidateId 发送本次 RecallNewsCandidates 或 SearchNews 返回的真实候选；候选标题和 URL 由服务端校验，不能由模型篡改。"; }
    public JsonNode getParametersSchema() {
        ObjectNode properties = mapper.createObjectNode();
        properties.set("candidateId", mapper.createObjectNode().put("type", "string")
                .put("description", "候选召回工具返回的 candidateId"));
        ObjectNode schema = mapper.createObjectNode().put("type", "object");
        schema.set("properties", properties);
        schema.set("required", mapper.createArrayNode().add("candidateId"));
        return schema;
    }

    public JsonNode execute(AgentContext context, JsonNode arguments) {
        if (Boolean.TRUE.equals(context.state().get(STATE_SENT))) {
            return mapper.createObjectNode().put("status", "blocked").put("message", "一次 Agent Run 最多发送一条通知");
        }
        String candidateId = arguments.path("candidateId").asText("").trim();
        Object candidateObject = context.state().get(RecallNewsCandidatesTool.STATE_CANDIDATE_NEWS);
        if (!(candidateObject instanceof java.util.Map<?, ?> candidates)
                || !(candidates.get(candidateId) instanceof NewsItemDto candidate)) {
            return mapper.createObjectNode().put("status", "error").put("message", "candidateId 不属于本次 Agent Run 的候选集合");
        }
        AgentPolicyService.PolicyDecision policy = policyService.check(context.userId());
        if (!policy.allowed()) return mapper.createObjectNode().put("status", "blocked").put("message", policy.reason());
        WebNotification notification = notificationService.create(context.userId(), candidate.title(),
                candidate.description() == null || candidate.description().isBlank() ? candidate.title() : candidate.description(),
                candidate.url());
        context.state().put(STATE_SENT, true);
        Object metadataObject = context.state().get(RecallNewsCandidatesTool.STATE_CANDIDATE_METADATA);
        if (metadataObject instanceof java.util.Map<?, ?> metadata
                && metadata.get(candidateId) instanceof com.example.newsagent.recommendation.CandidateNews selected) {
            context.state().put(RecallNewsCandidatesTool.STATE_SELECTED_CANDIDATE, selected);
        } else {
            context.state().put(RecallNewsCandidatesTool.STATE_SELECTED_CANDIDATE,
                    new com.example.newsagent.recommendation.CandidateNews(candidate));
        }
        return mapper.createObjectNode().put("status", "success").put("message", "站内通知创建成功")
                .put("notificationId", notification.getId()).put("candidateId", candidateId)
                .put("title", candidate.title()).put("url", candidate.url())
                .put("todayCount", notificationService.todayCount(context.userId()))
                .put("dailyLimit", policyService.properties().getMaxDailyNotifications());
    }
}
