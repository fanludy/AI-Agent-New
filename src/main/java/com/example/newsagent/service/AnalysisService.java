package com.example.newsagent.service;

import com.example.newsagent.client.LlmClient;
import com.example.newsagent.dto.AnalysisResponse;
import com.example.newsagent.dto.NewsItemDto;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class AnalysisService {
    private final NewsService newsService;
    private final LlmClient llmClient;

    public AnalysisService(NewsService newsService, LlmClient llmClient) {
        this.newsService = newsService;
        this.llmClient = llmClient;
    }

    public AnalysisResponse stancePrism(String url) {
        NewsItemDto article = newsService.article(url);
        String result = llmClient.complete("你是立场棱镜。只能基于给定正文，从相反立场或受影响方视角提出三个可核验的风险点，不得把推断写成事实。",
                "标题：" + article.title() + "\n正文证据：" + article.content());
        return new AnalysisResponse(result, List.of(), false);
    }

    public AnalysisResponse butterfly(String url) {
        NewsItemDto article = newsService.article(url);
        String result = llmClient.complete("你负责做蝴蝶效应情景推演。必须基于正文事实，并明确说明这是推断而非预测。",
                "标题：" + article.title() + "\n正文事实：" + article.content());
        return new AnalysisResponse(result, List.of(), true);
    }
}
