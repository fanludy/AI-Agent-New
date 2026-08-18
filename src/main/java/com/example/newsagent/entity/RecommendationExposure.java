package com.example.newsagent.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "recommendation_exposures", indexes = {
        @Index(name = "idx_exposure_user_time", columnList = "userId,shownAt"),
        @Index(name = "idx_exposure_trace", columnList = "traceId,userId")
})
public class RecommendationExposure {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(nullable = false) private Long userId;
    @Column(columnDefinition = "TEXT") private String url;
    @Column(nullable = false, length = 24) private String category;
    @Column(nullable = false) private int position;
    @Column(nullable = false) private LocalDateTime shownAt;
    @Column(nullable = false, length = 64) private String traceId;

    protected RecommendationExposure() { }
    public RecommendationExposure(Long userId, String url, String category, int position,
                                  LocalDateTime shownAt, String traceId) {
        this.userId = userId; this.url = url; this.category = category; this.position = position;
        this.shownAt = shownAt; this.traceId = traceId;
    }
    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public String getUrl() { return url; }
    public String getCategory() { return category; }
    public int getPosition() { return position; }
    public LocalDateTime getShownAt() { return shownAt; }
    public String getTraceId() { return traceId; }
}
