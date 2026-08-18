package com.example.newsagent.client;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.List;

public interface LlmClient {

    ChatResponse chat(List<ChatMessage> messages, JsonNode toolDefinitions);

    String complete(String systemPrompt, String userPrompt);

    record ToolCall(String id, String name, JsonNode arguments) { }

    record ChatMessage(String role, String content, String toolCallId,
                       String toolName, List<ToolCall> toolCalls) {
        public static ChatMessage text(String role, String content) {
            return new ChatMessage(role, content, null, null, List.of());
        }
        public static ChatMessage assistant(String content, List<ToolCall> calls) {
            return new ChatMessage("assistant", content, null, null, calls);
        }
        public static ChatMessage tool(String toolCallId, String toolName, String content) {
            return new ChatMessage("tool", content, toolCallId, toolName, List.of());
        }
    }

    record ChatResponse(String content, List<ToolCall> toolCalls) { }
}
