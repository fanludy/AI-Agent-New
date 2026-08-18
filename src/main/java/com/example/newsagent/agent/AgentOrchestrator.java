package com.example.newsagent.agent;

import com.example.newsagent.client.LlmClient;
import com.example.newsagent.config.AppProperties;
import com.example.newsagent.entity.AgentTrace;
import com.example.newsagent.repository.AgentTraceRepository;
import com.example.newsagent.service.RecommendationService;
import com.example.newsagent.agent.tools.RecallNewsCandidatesTool;
import com.example.newsagent.recommendation.CandidateNews;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class AgentOrchestrator {
    private final ToolRegistry toolRegistry;
    private final LlmClient llmClient;
    private final AgentTraceRepository traceRepository;
    private final RecommendationService recommendationService;
    private final AppProperties.Agent properties;
    private final ObjectMapper mapper;

    public AgentOrchestrator(ToolRegistry toolRegistry, LlmClient llmClient, AgentTraceRepository traceRepository,
                             RecommendationService recommendationService, AppProperties appProperties, ObjectMapper mapper) {
        this.toolRegistry = toolRegistry;
        this.llmClient = llmClient;
        this.traceRepository = traceRepository;
        this.recommendationService = recommendationService;
        this.properties = appProperties.getAgent();
        this.mapper = mapper;
    }

    public RunOutcome run(Long userId, String trigger) {
        String runId = UUID.randomUUID().toString();
        AgentContext context = new AgentContext(userId, runId, trigger);
        List<LlmClient.ChatMessage> messages = new ArrayList<>();
        messages.add(LlmClient.ChatMessage.text("system", systemPrompt()));
        messages.add(LlmClient.ChatMessage.text("user", "完成一次个性化新闻推荐：先读历史与负向偏好，再运行四路新闻候选召回；必要时用 SearchMemory 补充长期记忆证据，然后只从候选集合中选择一条发送通知，最后输出结构化推荐说明。触发来源：" + trigger));
        try {
            for (int step = 1; step <= properties.getMaxSteps(); step++) {
                LlmClient.ChatResponse response = llmClient.chat(messages, toolRegistry.buildToolDefinitions());
                List<LlmClient.ToolCall> calls = response.toolCalls() == null ? List.of() : response.toolCalls();
                if (calls.isEmpty()) {
                    String finalText = response.content() == null || response.content().isBlank() ? "【推荐结果】未推荐\n【推荐新闻】无" : response.content().trim();
                    CandidateNews selected = context.state().get(RecallNewsCandidatesTool.STATE_SELECTED_CANDIDATE)
                            instanceof CandidateNews candidate ? candidate : null;
                    recommendationService.save(userId, runId, finalText, selected);
                    record(userId, runId, step, "FINAL", "", finalText, 0, true);
                    return new RunOutcome(runId, finalText, true);
                }
                messages.add(LlmClient.ChatMessage.assistant(response.content(), calls));
                for (LlmClient.ToolCall call : calls) {
                    JsonNode args = call.arguments() == null ? mapper.createObjectNode() : call.arguments();
                    AgentTool tool = toolRegistry.getTool(call.name());
                    long started = System.currentTimeMillis();
                    JsonNode observation;
                    boolean success;
                    if (tool == null) {
                        observation = mapper.createObjectNode().put("status", "error").put("message", "未找到工具：" + call.name());
                        success = false;
                    } else {
                        try {
                            observation = tool.execute(context, args);
                            success = toolExecutionSucceeded(observation);
                        } catch (Exception e) {
                            observation = mapper.createObjectNode().put("status", "error").put("message", e.getMessage() == null ? "工具执行失败" : e.getMessage());
                            success = false;
                        }
                    }
                    long latency = System.currentTimeMillis() - started;
                    record(userId, runId, step, call.name(), args.toString(), observation.toString(), latency, success);
                    messages.add(LlmClient.ChatMessage.tool(call.id(), call.name(), observation.toString()));
                }
            }
            String message = "Agent 达到最大执行轮数（" + properties.getMaxSteps() + "），已主动停止。";
            record(userId, runId, properties.getMaxSteps(), "ERROR", "", message, 0, false);
            return new RunOutcome(runId, message, false);
        } catch (Exception e) {
            String message = e.getMessage() == null ? "Agent 执行异常" : e.getMessage();
            record(userId, runId, -1, "ERROR", "", message, 0, false);
            return new RunOutcome(runId, message, false);
        }
    }

    private void record(Long userId, String runId, int step, String tool, String input, String output, long latency, boolean success) {
        traceRepository.save(new AgentTrace(runId, userId, step, tool, summary(input), summary(output), latency, success));
    }

    private String summary(String value) {
        String clean = value == null ? "" : value.trim();
        return clean.length() <= 1200 ? clean : clean.substring(0, 1200) + "…";
    }

    boolean toolExecutionSucceeded(JsonNode observation) {
        if (observation.has("executionSuccess")) {
            return observation.path("executionSuccess").asBoolean(false);
        }
        String status = observation.path("status").asText("success");
        return "success".equalsIgnoreCase(status)
                || "partial_success".equalsIgnoreCase(status)
                || "no_match".equalsIgnoreCase(status);
    }

    private String systemPrompt() {
        return "你是个性化新闻推荐 Agent。可用工具为 ReadUserHistory、RecallNewsCandidates、SearchMemory、SearchNews、SendNotification。" +
                "标准顺序：先 ReadUserHistory，再调用一次 RecallNewsCandidates。同一次 Run 不得主动重复调用 RecallNewsCandidates；即使 no_match 或 error 也不要重试相同无参数调用。" +
                "RecallNewsCandidates 返回 success 或 partial_success 时，必须保留并使用已有真实候选；先选择一个候选，只有确有必要才用该候选的一个具体 semanticTag 调用一次 SearchMemory。" +
                "SearchMemory 的 no_match 只表示缺少历史增强证据，不得据此丢弃或取消已经存在的候选。SearchMemory 查询一次只允许一个明确主题，不得拼接多个一级分类或多个兴趣词。" +
                "RecallNewsCandidates 返回 error 或真实 no_match 时，可从 ReadUserHistory 的最近高置信度 semanticTag 中只选一个具体主题调用 SearchNews 作为降级路径，不得无限重试。" +
                "SendNotification 才产生副作用，且只能提交 RecallNewsCandidates 或 SearchNews 实际返回的 candidateId；最多推荐一条。" +
                "最终只能依据工具真实返回，格式包含【推荐结果】【推荐新闻】【推荐主题】【近期兴趣依据】【长期记忆依据】【推荐理由】【负面偏好检查】。" +
                "不得输出或保存私有 Chain-of-Thought。";
    }

    public record RunOutcome(String runId, String finalText, boolean success) { }
}
