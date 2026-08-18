package com.example.newsagent.agent;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class ToolRegistry {
    private final Map<String, AgentTool> tools = new LinkedHashMap<>();
    private final ObjectMapper mapper;

    public ToolRegistry(List<AgentTool> toolList, ObjectMapper mapper) {
        this.mapper = mapper;
        toolList.forEach(tool -> tools.put(tool.getName(), tool));
    }

    public AgentTool getTool(String name) {
        if (name == null) return null;
        AgentTool direct = tools.get(name);
        if (direct != null) return direct;
        return tools.entrySet().stream().filter(e -> e.getKey().equalsIgnoreCase(name.trim()))
                .map(Map.Entry::getValue).findFirst().orElse(null);
    }

    public JsonNode buildToolDefinitions() {
        ArrayNode array = mapper.createArrayNode();
        tools.values().forEach(tool -> {
            ObjectNode function = mapper.createObjectNode().put("name", tool.getName()).put("description", tool.getDescription());
            function.set("parameters", tool.getParametersSchema());
            array.add(mapper.createObjectNode().put("type", "function").set("function", function));
        });
        return array;
    }

    public int size() { return tools.size(); }
}
