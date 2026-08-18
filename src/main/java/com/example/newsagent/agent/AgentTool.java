package com.example.newsagent.agent;

import com.fasterxml.jackson.databind.JsonNode;

public interface AgentTool {
    String getName();
    String getDescription();
    JsonNode getParametersSchema();
    JsonNode execute(AgentContext context, JsonNode arguments);
}
