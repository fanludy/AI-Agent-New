package com.example.newsagent.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;
import java.util.List;

@Entity
@Table(name = "knowledge_memories", indexes = @Index(name = "idx_memory_user_time", columnList = "userId,timestamp"))
public class KnowledgeMemory {
    public static final int MAX_TEXT_CONTENT_LENGTH = 1200;

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false)
    private Long userId;
    @Column(nullable = false)
    private String docName;
    @Column(nullable = false)
    private String semanticTag;
    @Column(nullable = false)
    private String broadCategory;
    @Column(nullable = false, length = MAX_TEXT_CONTENT_LENGTH)
    private String textContent;
    @Convert(converter = VectorListConverter.class)
    @Column(nullable = false, columnDefinition = "TEXT")
    private List<Double> vector;
    @Column(nullable = false)
    private LocalDateTime timestamp;
    @Column(nullable = false, length = 1000)
    private String sourceUrl;
    @Column(nullable = false, length = 32)
    private String contentSource;

    protected KnowledgeMemory() { }

    public KnowledgeMemory(Long userId, String docName, String semanticTag, String broadCategory,
                           String textContent, List<Double> vector, String sourceUrl, String contentSource) {
        this.userId = userId;
        this.docName = docName;
        this.semanticTag = semanticTag;
        this.broadCategory = broadCategory;
        this.textContent = textContent;
        this.vector = vector;
        this.sourceUrl = sourceUrl;
        this.contentSource = contentSource;
        this.timestamp = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public String getDocName() { return docName; }
    public String getSemanticTag() { return semanticTag; }
    public String getBroadCategory() { return broadCategory; }
    public String getTextContent() { return textContent; }
    public List<Double> getVector() { return vector; }
    public LocalDateTime getTimestamp() { return timestamp; }
    public String getSourceUrl() { return sourceUrl; }
    public String getContentSource() { return contentSource; }
}
