package com.example.newsagent.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;
import java.util.List;

@Entity
@Table(name = "article_cache", uniqueConstraints = @UniqueConstraint(name = "uk_article_url", columnNames = "url"))
public class ArticleCache {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false)
    private String title;
    @Column(nullable = false, length = 2000)
    private String description;
    @Column(nullable = false, length = 12000)
    private String content;
    @Column(nullable = false)
    private String broadCategory;
    @Column(nullable = false)
    private String semanticTag;
    @Column(nullable = false, length = 1000)
    private String url;
    @Column(nullable = false)
    private String source;
    @Column(nullable = false)
    private LocalDateTime publishTime;
    @Column(nullable = false)
    private LocalDateTime fetchedAt;
    @Column(nullable = false, length = 32)
    private String contentSource;
    @Convert(converter = VectorListConverter.class)
    @Column(columnDefinition = "TEXT")
    private List<Double> semanticVector;
    @Column(length = 64)
    private String vectorTextHash;

    protected ArticleCache() { }

    public ArticleCache(String title, String description, String content, String broadCategory,
                        String semanticTag, String url, String source, LocalDateTime publishTime, String contentSource) {
        update(title, description, content, broadCategory, semanticTag, source, publishTime, contentSource);
        this.url = url;
    }

    public void update(String title, String description, String content, String broadCategory,
                       String semanticTag, String source, LocalDateTime publishTime, String contentSource) {
        this.title = title;
        this.description = description;
        this.content = content == null ? "" : content;
        this.broadCategory = broadCategory;
        this.semanticTag = semanticTag;
        this.source = source;
        this.publishTime = publishTime == null ? LocalDateTime.now() : publishTime;
        this.fetchedAt = LocalDateTime.now();
        this.contentSource = contentSource;
    }

    public void updateSemanticVector(List<Double> semanticVector, String vectorTextHash) {
        this.semanticVector = semanticVector == null ? List.of() : List.copyOf(semanticVector);
        this.vectorTextHash = vectorTextHash;
    }

    public Long getId() { return id; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public String getContent() { return content; }
    public String getBroadCategory() { return broadCategory; }
    public String getSemanticTag() { return semanticTag; }
    public String getUrl() { return url; }
    public String getSource() { return source; }
    public LocalDateTime getPublishTime() { return publishTime; }
    public LocalDateTime getFetchedAt() { return fetchedAt; }
    public String getContentSource() { return contentSource; }
    public List<Double> getSemanticVector() { return semanticVector == null ? List.of() : semanticVector; }
    public String getVectorTextHash() { return vectorTextHash; }
}
