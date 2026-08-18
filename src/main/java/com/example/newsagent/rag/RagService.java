package com.example.newsagent.rag;

import com.example.newsagent.client.LlmClient;
import com.example.newsagent.config.AppProperties;
import com.example.newsagent.dto.AnalysisResponse;
import com.example.newsagent.dto.EvidenceDto;
import com.example.newsagent.dto.RagResponse;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;

@Service
public class RagService {
    private static final String NO_EVIDENCE = "根据当前检索到的文章内容，无法确定。";

    private final ChunkRetriever retriever;
    private final AppProperties.Rag properties;
    private final LlmClient llmClient;

    public RagService(ChunkRetriever retriever, AppProperties appProperties, LlmClient llmClient) {
        this.retriever = retriever;
        this.properties = appProperties.getRag();
        this.llmClient = llmClient;
    }

    public RagResponse ask(Long userId, String sourceUrl, String question) {
        List<ChunkRetriever.Result> results = retriever.searchByUrl(userId, sourceUrl, question,
                properties.getArticleQaTopK(), properties.getArticleQaMinSimilarity());
        List<EvidenceDto> evidence = evidence(results);
        if (evidence.isEmpty()) return new RagResponse(NO_EVIDENCE, List.of());
        String prompt = "问题：" + question + "\n检索证据：\n" + evidenceText(evidence) +
                "\n只能依据以上证据回答；证据不足时明确说无法确定。";
        String answer = llmClient.complete("你是严格的 RAG 问答助手，不使用检索证据以外的常识补答。", prompt);
        return new RagResponse(answer, evidence);
    }

    public AnalysisResponse memoryEcho(Long userId, String sourceUrl) {
        List<ChunkRetriever.Result> results = retriever.searchRelatedToArticle(userId, sourceUrl,
                properties.getRelatedMemoryTopK(), properties.getRelatedMemoryMinSimilarity());
        List<EvidenceDto> evidence = evidence(results);
        if (results.isEmpty() || results.get(0).score() < properties.getMemoryTriggerSimilarity()) {
            return new AnalysisResponse("未发现足够强的长期记忆关联。", evidence, false);
        }
        String answer = llmClient.complete("你负责判断当前文章与长期记忆证据是否存在真实关联，连不上必须回答无关联。",
                evidenceText(evidence));
        return new AnalysisResponse(answer, evidence, false);
    }

    private List<EvidenceDto> evidence(List<ChunkRetriever.Result> results) {
        return java.util.stream.IntStream.range(0, results.size()).mapToObj(i -> {
            ChunkRetriever.Result result = results.get(i);
            return new EvidenceDto(i + 1, result.chunk().getChunkIndex(),
                    Double.parseDouble(String.format(Locale.US, "%.4f", result.score())),
                    result.chunk().getTextContent(), result.chunk().getSourceUrl(), result.chunk().getArticleTitle());
        }).toList();
    }

    private String evidenceText(List<EvidenceDto> evidence) {
        return evidence.stream().map(e -> "[Chunk " + e.chunkIndex() + ", similarity=" + e.similarity() + "] " + e.text())
                .reduce((a, b) -> a + "\n" + b).orElse("");
    }
}
