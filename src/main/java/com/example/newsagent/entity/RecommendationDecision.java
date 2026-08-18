package com.example.newsagent.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "recommendation_decisions", indexes = @Index(name = "idx_decision_user_time", columnList = "userId,createdAt"))
public class RecommendationDecision {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false)
    private Long userId;
    @Column(nullable = false, length = 64)
    private String runId;
    @Column(nullable = false, length = 5000)
    private String content;
    @Column(length = 64)
    private String selectedCandidateId;
    @Column(length = 500)
    private String selectedTitle;
    @Column(length = 1000)
    private String selectedUrl;
    @Column(length = 255)
    private String recallSources;
    @Column(length = 1000)
    private String matchedInterests;
    @Column(columnDefinition = "TEXT")
    private String scoreBreakdownJson;
    @Column(nullable = false)
    private LocalDateTime createdAt;

    protected RecommendationDecision() { }

    public RecommendationDecision(Long userId, String runId, String content) {
        this(userId, runId, content, null, null, null, null, null, null);
    }

    public RecommendationDecision(Long userId, String runId, String content, String selectedCandidateId,
                                  String selectedTitle, String selectedUrl, String recallSources,
                                  String matchedInterests, String scoreBreakdownJson) {
        this.userId = userId;
        this.runId = runId;
        this.content = content;
        this.selectedCandidateId = selectedCandidateId;
        this.selectedTitle = selectedTitle;
        this.selectedUrl = selectedUrl;
        this.recallSources = recallSources;
        this.matchedInterests = matchedInterests;
        this.scoreBreakdownJson = scoreBreakdownJson;
        this.createdAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public String getRunId() { return runId; }
    public String getContent() { return content; }
    public String getSelectedCandidateId() { return selectedCandidateId; }
    public String getSelectedTitle() { return selectedTitle; }
    public String getSelectedUrl() { return selectedUrl; }
    public String getRecallSources() { return recallSources; }
    public String getMatchedInterests() { return matchedInterests; }
    public String getScoreBreakdownJson() { return scoreBreakdownJson; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
