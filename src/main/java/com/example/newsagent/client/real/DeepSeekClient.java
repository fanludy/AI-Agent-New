package com.example.newsagent.client.real;

import com.example.newsagent.client.LlmClient;
import com.example.newsagent.config.AppProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.context.annotation.Profile;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.List;

@Component
@Profile("real")
public class DeepSeekClient implements LlmClient {

    private final AppProperties properties;
    private final ObjectMapper mapper;
    private final RestClient restClient = RestClientFactory.create();

    public DeepSeekClient(AppProperties properties, ObjectMapper mapper) {
        this.properties = properties;
        this.mapper = mapper;
    }

    @Override
    public ChatResponse chat(List<ChatMessage> messages, JsonNode toolDefinitions) {
        ObjectNode body = baseBody(messages);
        if (toolDefinitions != null && toolDefinitions.isArray() && !toolDefinitions.isEmpty()) {
            body.set("tools", toolDefinitions);
            body.put("tool_choice", "auto");
        }
        JsonNode message = invoke(body).path("choices").path(0).path("message");
        List<ToolCall> calls = new ArrayList<>();
        for (JsonNode call : message.path("tool_calls")) {
            String rawArgs = call.path("function").path("arguments").asText("{}");
            JsonNode args;
            try { args = mapper.readTree(rawArgs); }
            catch (Exception ignored) { args = mapper.createObjectNode(); }
            calls.add(new ToolCall(call.path("id").asText(), call.path("function").path("name").asText(), args));
        }
        return new ChatResponse(message.path("content").isNull() ? null : message.path("content").asText(""), calls);
    }

    @Override
    public String complete(String systemPrompt, String userPrompt) {
        List<ChatMessage> messages = List.of(ChatMessage.text("system", systemPrompt), ChatMessage.text("user", userPrompt));
        return invoke(baseBody(messages)).path("choices").path(0).path("message").path("content").asText("");
    }

    private ObjectNode baseBody(List<ChatMessage> messages) {
        ensureConfigured();
        ObjectNode body = mapper.createObjectNode();
        body.put("model", properties.getDeepseek().getModel());
        body.put("temperature", 0.2);
        body.set("thinking", mapper.createObjectNode().put("type", "disabled"));
        ArrayNode array = body.putArray("messages");
        for (ChatMessage message : messages) {
            ObjectNode item = array.addObject().put("role", message.role());
            if (message.content() == null) item.putNull("content"); else item.put("content", message.content());
            if ("assistant".equals(message.role()) && message.toolCalls() != null && !message.toolCalls().isEmpty()) {
                ArrayNode calls = item.putArray("tool_calls");
                for (ToolCall call : message.toolCalls()) {
                    ObjectNode c = calls.addObject().put("id", call.id()).put("type", "function");
                    c.putObject("function").put("name", call.name()).put("arguments", call.arguments().toString());
                }
            }
            if ("tool".equals(message.role())) item.put("tool_call_id", message.toolCallId());
        }
        return body;
    }

    private JsonNode invoke(ObjectNode body) {
        try {
            String response = restClient.post()
                    .uri(properties.getDeepseek().getUrl())
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("Authorization", "Bearer " + properties.getDeepseek().getApiKey())
                    .body(body)
                    .retrieve()
                    .body(String.class);
            return mapper.readTree(response == null ? "{}" : response);
        } catch (Exception e) {
            throw new IllegalStateException("DeepSeek 调用失败：" + e.getMessage(), e);
        }
    }

    private void ensureConfigured() {
        if (!properties.getDeepseek().isConfigured()) throw new IllegalStateException("DeepSeek 服务未配置");
    }
}
