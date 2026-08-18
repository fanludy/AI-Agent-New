package com.example.newsagent.agent.tools;

import com.example.newsagent.agent.AgentContext;
import com.example.newsagent.agent.AgentTool;
import com.example.newsagent.dto.NewsItemDto;
import com.example.newsagent.recommendation.CandidateIds;
import com.example.newsagent.recommendation.CandidateNews;
import com.example.newsagent.service.NewsService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@Order(4)
public class SearchNewsTool implements AgentTool {
    public static final String STATE_LAST_NEWS = "lastNews";
    private final NewsService newsService;
    private final ObjectMapper mapper;

    public SearchNewsTool(NewsService newsService, ObjectMapper mapper) {
        this.newsService = newsService;
        this.mapper = mapper;
    }

    public String getName() { return "SearchNews"; }
    public String getDescription() { return "根据具体关键词寻找真实候选新闻，只负责搜索，不发送通知。"; }
    public JsonNode getParametersSchema() {
        ObjectNode properties = mapper.createObjectNode();
        properties.set("keyword", mapper.createObjectNode().put("type", "string").put("description", "具体新闻搜索关键词"));
        ObjectNode schema = mapper.createObjectNode().put("type", "object");
        schema.set("properties", properties);
        schema.set("required", mapper.createArrayNode().add("keyword"));
        return schema;
    }

    public JsonNode execute(AgentContext context, JsonNode arguments) {
        String keyword = arguments.path("keyword").asText("").trim();
        if (keyword.isEmpty()) return mapper.createObjectNode().put("status", "error").put("message", "keyword 不能为空");
        List<NewsItemDto> items = newsService.searchForAgent(context.userId(), keyword, 1);
        if (items.isEmpty()) return mapper.createObjectNode().put("status", "error").put("message", "没有未被屏蔽的新闻候选");
        NewsItemDto item = items.get(0);
        context.state().put(STATE_LAST_NEWS, item);
        String candidateId = CandidateIds.from(item);
        java.util.Map<String, NewsItemDto> newsById = new java.util.LinkedHashMap<>();
        Object previousNews = context.state().get(RecallNewsCandidatesTool.STATE_CANDIDATE_NEWS);
        if (previousNews instanceof java.util.Map<?, ?> previous) previous.forEach((key, value) -> {
            if (key instanceof String id && value instanceof NewsItemDto news) newsById.put(id, news);
        });
        newsById.put(candidateId, item);
        context.state().put(RecallNewsCandidatesTool.STATE_CANDIDATE_NEWS, java.util.Map.copyOf(newsById));
        ObjectNode news = mapper.createObjectNode().put("candidateId", candidateId)
                .put("keyword", keyword).put("title", item.title())
                .put("description", item.description()).put("url", item.url())
                .put("broadCategory", item.broadCategory()).put("semanticTag", item.semanticTag());
        return mapper.createObjectNode().put("status", "success").set("news", news);
    }
}
