package com.example.newsagent.client.real;

import com.example.newsagent.client.EmbeddingClient;
import com.example.newsagent.config.AppProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.context.annotation.Profile;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.List;

@Component
@Profile("real")
public class RemoteEmbeddingClient implements EmbeddingClient {
    private final AppProperties properties;
    private final ObjectMapper mapper;
    private final RestClient restClient = RestClientFactory.create();

    public RemoteEmbeddingClient(AppProperties properties, ObjectMapper mapper) {
        this.properties = properties;
        this.mapper = mapper;
    }

    @Override
    public List<Double> embed(String text) {
        if (!properties.getEmbedding().isConfigured()) throw new IllegalStateException("Embedding 服务未配置");
        if (text == null || text.isBlank()) return List.of();
        try {
            ObjectNode body = mapper.createObjectNode().put("model", properties.getEmbedding().getModel()).put("input", text);
            String response = restClient.post().uri(properties.getEmbedding().getUrl())
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("Authorization", "Bearer " + properties.getEmbedding().getApiKey())
                    .body(body).retrieve().body(String.class);
            JsonNode values = mapper.readTree(response == null ? "{}" : response).path("data").path(0).path("embedding");
            List<Double> vector = new ArrayList<>();
            values.forEach(value -> vector.add(value.asDouble()));
            return vector;
        } catch (Exception e) {
            throw new IllegalStateException("Embedding 调用失败：" + e.getMessage(), e);
        }
    }
}
