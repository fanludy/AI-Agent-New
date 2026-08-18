package com.example.newsagent.agent.tools;

import com.example.newsagent.agent.AgentContext;
import com.example.newsagent.agent.AgentTool;
import com.example.newsagent.entity.KnowledgeMemory;
import com.example.newsagent.entity.Preference;
import com.example.newsagent.service.MemoryService;
import com.example.newsagent.service.PreferenceService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@Order(1)
public class ReadUserHistoryTool implements AgentTool {
    private final MemoryService memoryService;
    private final PreferenceService preferenceService;
    private final ObjectMapper mapper;

    public ReadUserHistoryTool(MemoryService memoryService, PreferenceService preferenceService, ObjectMapper mapper) {
        this.memoryService = memoryService;
        this.preferenceService = preferenceService;
        this.mapper = mapper;
    }

    public String getName() { return "ReadUserHistory"; }
    public String getDescription() { return "无需参数。读取当前用户最近 5 条阅读记录与明确不感兴趣的关键词。"; }
    public JsonNode getParametersSchema() { return mapper.createObjectNode().put("type", "object").set("properties", mapper.createObjectNode()); }

    public JsonNode execute(AgentContext context, JsonNode arguments) {
        List<KnowledgeMemory> recent = memoryService.recent(context.userId());
        List<Preference> blocked = preferenceService.blocked(context.userId());
        ObjectNode result = mapper.createObjectNode().put("status", "success").put("hasHistory", !recent.isEmpty());
        ArrayNode recentNode = result.putArray("recent");
        recent.forEach(memory -> recentNode.addObject().put("title", memory.getDocName())
                .put("semanticTag", memoryService.resolvedSemanticTag(memory)).put("broadCategory", memory.getBroadCategory())
                .put("sourceUrl", memory.getSourceUrl()));
        ArrayNode blockedNode = result.putArray("blockedKeywords");
        blocked.forEach(preference -> blockedNode.add(preference.getKeyword()));
        return result;
    }
}
