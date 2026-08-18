package com.example.newsagent.rag;

import com.example.newsagent.client.EmbeddingClient;
import com.example.newsagent.entity.ArticleChunk;
import com.example.newsagent.repository.ArticleChunkRepository;
import org.springframework.stereotype.Component;

import java.util.*;

@Component
public class ChunkRetriever {
    private final ArticleChunkRepository repository;
    private final EmbeddingClient embeddingClient;

    public ChunkRetriever(ArticleChunkRepository repository, EmbeddingClient embeddingClient) {
        this.repository = repository;
        this.embeddingClient = embeddingClient;
    }

    public record Result(ArticleChunk chunk, double score) { }

    public List<Result> searchAll(Long userId, String query, int topK, double minSimilarity,
                                  boolean oneChunkPerArticle) {
        if (query == null || query.isBlank()) return List.of();
        return rank(embeddingClient.embed(query.trim()), repository.findAllByUserIdOrderByCreatedAtDesc(userId),
                topK, minSimilarity, oneChunkPerArticle);
    }

    public List<Result> searchByUrl(Long userId, String sourceUrl, String query, int topK, double minSimilarity) {
        if (sourceUrl == null || sourceUrl.isBlank() || query == null || query.isBlank()) return List.of();
        return rank(embeddingClient.embed(query.trim()),
                repository.findByUserIdAndSourceUrlOrderByChunkIndexAsc(userId, sourceUrl),
                topK, minSimilarity, false);
    }

    public List<Result> searchRelatedToArticle(Long userId, String currentUrl, int topK, double minSimilarity) {
        List<ArticleChunk> current = repository.findByUserIdAndSourceUrlOrderByChunkIndexAsc(userId, currentUrl);
        if (current.isEmpty()) return List.of();
        String currentTitle = current.get(0).getArticleTitle();
        List<Result> matches = new ArrayList<>();
        for (ArticleChunk history : repository.findAllByUserIdOrderByCreatedAtDesc(userId)) {
            if (history.getSourceUrl().equals(currentUrl) || history.getArticleTitle().equals(currentTitle)) continue;
            double best = current.stream().mapToDouble(c -> VectorUtils.cosineSimilarity(c.getVector(), history.getVector())).max().orElse(0.0);
            if (best >= minSimilarity) matches.add(new Result(history, best));
        }
        return deduplicate(matches, topK);
    }

    private List<Result> rank(List<Double> queryVector, List<ArticleChunk> chunks, int topK,
                              double minSimilarity, boolean onePerArticle) {
        if (queryVector == null || queryVector.isEmpty()) return List.of();
        List<Result> matches = chunks.stream()
                .map(chunk -> new Result(chunk, VectorUtils.cosineSimilarity(queryVector, chunk.getVector())))
                .filter(result -> result.score() >= minSimilarity)
                .sorted(Comparator.comparingDouble(Result::score).reversed())
                .toList();
        int safeTopK = Math.max(1, Math.min(topK, 10));
        return onePerArticle ? deduplicate(matches, safeTopK) : matches.stream().limit(safeTopK).toList();
    }

    private List<Result> deduplicate(List<Result> matches, int topK) {
        Set<String> used = new HashSet<>();
        List<Result> result = new ArrayList<>();
        matches.stream().sorted(Comparator.comparingDouble(Result::score).reversed()).forEach(match -> {
            if (result.size() < Math.max(1, Math.min(topK, 10)) && used.add(match.chunk().getSourceUrl())) result.add(match);
        });
        return result;
    }
}
