package com.example.newsagent.service;

import com.example.newsagent.client.EmbeddingClient;
import com.example.newsagent.dto.NewsItemDto;
import com.example.newsagent.entity.ArticleChunk;
import com.example.newsagent.entity.KnowledgeMemory;
import com.example.newsagent.repository.ArticleChunkRepository;
import com.example.newsagent.repository.KnowledgeMemoryRepository;
import com.example.newsagent.rag.TextChunker;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.List;

@Service
public class MemoryService {
    private static final Logger log = LoggerFactory.getLogger(MemoryService.class);
    private final KnowledgeMemoryRepository memoryRepository;
    private final ArticleChunkRepository chunkRepository;
    private final EmbeddingClient embeddingClient;
    private final TextChunker textChunker;
    private final SemanticTagService semanticTagService;

    public MemoryService(KnowledgeMemoryRepository memoryRepository, ArticleChunkRepository chunkRepository,
                         EmbeddingClient embeddingClient, TextChunker textChunker,
                         SemanticTagService semanticTagService) {
        this.memoryRepository = memoryRepository;
        this.chunkRepository = chunkRepository;
        this.embeddingClient = embeddingClient;
        this.textChunker = textChunker;
        this.semanticTagService = semanticTagService;
    }

    @Transactional
    public void recordReadAndIndex(Long userId, NewsItemDto article) {
        ensureIndexed(userId, article);
        if (!hasIndexableFullContent(article)) return;
        boolean recentlyRecorded = memoryRepository.findFirstByUserIdAndSourceUrlOrderByTimestampDesc(userId, article.url())
                .filter(memory -> Duration.between(memory.getTimestamp(), LocalDateTime.now()).toMinutes() < 5)
                .isPresent();
        if (!recentlyRecorded) {
            String material = article.content() == null || article.content().isBlank() ? article.description() : article.content();
            String semanticTag = semanticTagService.resolveSemanticTag(article.title(), article.description(),
                    article.content(), article.broadCategory(), article.semanticTag());
            memoryRepository.save(new KnowledgeMemory(userId, article.title(), semanticTag, article.broadCategory(),
                    abbreviate(material, KnowledgeMemory.MAX_TEXT_CONTENT_LENGTH), embeddingClient.embed(material),
                    article.url(), article.contentSource()));
        }
    }

    @Transactional
    public void ensureIndexed(Long userId, NewsItemDto article) {
        List<ArticleChunk> existing = chunkRepository.findByUserIdAndSourceUrlOrderByChunkIndexAsc(userId, article.url());
        if (!hasIndexableFullContent(article)) {
            if (!existing.isEmpty()) {
                chunkRepository.deleteAllInBatch(existing);
                chunkRepository.flush();
                log.info("RAG_INDEX action=DELETE url={} oldChunks={} reason=CONTENT_NOT_INDEXABLE",
                        article.url(), existing.size());
            }
            return;
        }
        String material = article.content();
        List<String> chunks = textChunker.split(material);
        boolean unchanged = existing.size() == chunks.size();
        for (int i = 0; unchanged && i < chunks.size(); i++) {
            unchanged = chunks.get(i).equals(existing.get(i).getTextContent());
        }
        String contentHash = sha256(material);
        if (unchanged) {
            log.debug("RAG_INDEX action=REUSE url={} chunks={} contentHash={}",
                    article.url(), chunks.size(), contentHash);
            return;
        }
        log.info("RAG_INDEX action=REBUILD url={} oldChunks={} newChunks={} contentHash={}",
                article.url(), existing.size(), chunks.size(), contentHash);
        if (!existing.isEmpty()) {
            chunkRepository.deleteAllInBatch(existing);
            chunkRepository.flush();
        }
        for (int i = 0; i < chunks.size(); i++) {
            chunkRepository.save(new ArticleChunk(userId, article.title(), article.url(), i, chunks.get(i), embeddingClient.embed(chunks.get(i))));
        }
    }

    public List<KnowledgeMemory> recent(Long userId) { return memoryRepository.findTop5ByUserIdOrderByTimestampDesc(userId); }

    public List<String> recentTags(Long userId) {
        return new LinkedHashSet<>(memoryRepository.findTop20ByUserIdOrderByTimestampDesc(userId).stream()
                .map(this::validatedRecentTag)
                .filter(tag -> tag != null && !tag.isBlank()).toList()).stream().limit(8).toList();
    }

    public String resolvedSemanticTag(KnowledgeMemory memory) {
        return semanticTagService.resolveSemanticTag(memory.getDocName(), memory.getTextContent(),
                memory.getTextContent(), memory.getBroadCategory(), memory.getSemanticTag());
    }

    private String validatedRecentTag(KnowledgeMemory memory) {
        String tag = resolvedSemanticTag(memory);
        return semanticTagService.isHighQualityTag(tag, memory.getBroadCategory(),
                memory.getDocName(), memory.getTextContent()) ? tag : "";
    }

    private boolean hasIndexableFullContent(NewsItemDto article) {
        return article != null && article.content() != null && !article.content().isBlank()
                && !ArticleContentService.isSummaryOnlySource(article.contentSource());
    }

    private String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(digest);
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    static String abbreviate(String value, int max) {
        if (value == null) return null;
        if (max <= 0) return "";
        if (value.length() <= max) return value;
        if (max == 1) return "…";
        return value.substring(0, max - 1) + "…";
    }
}
