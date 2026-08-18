package com.example.newsagent.client.real;

import com.example.newsagent.client.NewsProvider;
import com.example.newsagent.config.AppProperties;
import com.example.newsagent.dto.NewsItemDto;
import com.example.newsagent.service.SemanticTagService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Component
@Profile("real")
public class TianApiNewsProvider implements NewsProvider {
    private final AppProperties properties;
    private final ObjectMapper mapper;
    private final SemanticTagService semanticTagService;
    private final RestClient restClient = RestClientFactory.create();

    public TianApiNewsProvider(AppProperties properties, ObjectMapper mapper, SemanticTagService semanticTagService) {
        this.properties = properties;
        this.mapper = mapper;
        this.semanticTagService = semanticTagService;
    }

    @Override
    public List<NewsItemDto> search(String keyword, int limit) {
        return search(keyword, limit, 1, false);
    }

    @Override
    public List<NewsItemDto> search(String keyword, int limit, int page, boolean randomize) {
        if (!properties.getNews().isConfigured()) throw new IllegalStateException("天行新闻服务未配置");
        try {
            UriComponentsBuilder request = UriComponentsBuilder.fromUriString(properties.getNews().getUrl())
                    .queryParam("key", properties.getNews().getApiKey())
                    .queryParam("num", Math.max(1, Math.min(limit, 20)))
                    .queryParam("form", 1)
                    .queryParam("page", Math.max(1, page));
            if (randomize) request.queryParam("rand", 1);
            String normalizedKeyword = keyword == null ? "" : keyword.trim();
            if (!normalizedKeyword.isBlank() && !"全部".equals(normalizedKeyword)
                    && !"热点".equals(normalizedKeyword)) {
                request.queryParam("word", normalizedKeyword);
            }
            String uri = request.build().encode().toUriString();
            String response = restClient.get().uri(uri).retrieve().body(String.class);
            JsonNode root = mapper.readTree(response == null ? "{}" : response);
            if (root.path("code").asInt() != 200) throw new IllegalStateException("新闻 API 返回异常");
            List<NewsItemDto> items = new ArrayList<>();
            JsonNode result = root.path("result");
            JsonNode newsList = result.path("list");
            if (!newsList.isArray()) newsList = result.path("newslist");
            for (JsonNode node : newsList) {
                String title = node.path("title").asText("");
                String description = node.path("description").asText(title);
                String category = semanticTagService.resolveBroadCategory(keyword, title, description);
                String semanticTag = semanticTagService.resolveSemanticTag(
                        title, description, "", category, "");
                items.add(new NewsItemDto(title, description, "", category,
                        semanticTag,
                        node.path("url").asText(""), node.path("source").asText("天行新闻"),
                        LocalDateTime.now(), "REMOTE_DESCRIPTION"));
            }
            return items;
        } catch (Exception e) {
            throw new IllegalStateException("天行新闻调用失败：" + e.getMessage(), e);
        }
    }

}
