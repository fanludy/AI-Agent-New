package com.example.newsagent.client.demo;

import com.example.newsagent.client.EmbeddingClient;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
@Profile("!real")
public class DemoEmbeddingClient implements EmbeddingClient {

    private static final int DIMENSIONS = 128;
    private static final Map<String, Integer> CONCEPTS = new LinkedHashMap<>();

    static {
        String[] concepts = {"人工智能", "AI", "Agent", "智能体", "工具调用", "芯片", "科技",
                "睡眠", "健康", "运动", "利率", "财经", "投资", "教育", "课堂",
                "环保", "绿色", "储能", "能源", "通知", "推荐", "记忆", "RAG", "检索"};
        for (int i = 0; i < concepts.length; i++) CONCEPTS.put(concepts[i], i);
    }

    @Override
    public List<Double> embed(String text) {
        double[] vector = new double[DIMENSIONS];
        String clean = text == null ? "" : text.replaceAll("\\s+", "").toLowerCase();
        if (clean.isBlank()) return List.of();

        for (Map.Entry<String, Integer> entry : CONCEPTS.entrySet()) {
            if (clean.contains(entry.getKey().toLowerCase())) vector[entry.getValue()] += 5.0;
        }
        for (int i = 0; i < clean.length(); i++) {
            char c = clean.charAt(i);
            if ("，。！？、；：的了是在和与及一个".indexOf(c) >= 0) continue;
            vector[32 + Math.floorMod(Character.hashCode(c), DIMENSIONS - 32)] += 0.35;
            if (i + 1 < clean.length()) {
                String gram = clean.substring(i, i + 2);
                vector[32 + Math.floorMod(gram.hashCode(), DIMENSIONS - 32)] += 0.8;
            }
        }

        double norm = 0.0;
        for (double value : vector) norm += value * value;
        norm = Math.sqrt(norm);
        List<Double> result = new ArrayList<>(DIMENSIONS);
        for (double value : vector) result.add(norm == 0.0 ? 0.0 : value / norm);
        return result;
    }
}
