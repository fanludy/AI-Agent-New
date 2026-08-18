package com.example.newsagent.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "recall_candidate_traces", indexes = {
        @Index(name = "idx_recall_candidate_trace", columnList = "traceId,userId"),
        @Index(name = "idx_recall_candidate_url", columnList = "userId,urlHash")
})
public class RecallCandidateTrace {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(nullable = false, length = 64) private String traceId;
    @Column(nullable = false) private Long userId;
    @Column(length = 80) private String candidateId;
    @Column(nullable = false, length = 500) private String title;
    @Column(columnDefinition = "TEXT") private String url;
    @Column(length = 64) private String urlHash;
    @Column(length = 24) private String broadCategory;
    @Column(length = 80) private String semanticTag;
    private LocalDateTime publishTime;
    @Column(nullable = false) private double providerRankScore;
    @Column(columnDefinition = "TEXT") private String recallSourcesJson;
    @Column(nullable = false) private double recentScore;
    @Column(nullable = false) private double semanticScore;
    @Column(nullable = false) private double explorationScore;
    @Column(nullable = false) private double hotFreshScore;
    @Column(nullable = false) private double freshnessScore;
    @Column(nullable = false) private double multiHitBonus;
    @Column(nullable = false) private double exposurePenalty;
    @Column(nullable = false) private double finalScore;
    @Column(columnDefinition = "TEXT") private String matchedInterestTagsJson;
    @Column(columnDefinition = "TEXT") private String signalReasonsJson;
    @Column(nullable = false) private boolean filtered;
    @Column(length = 48) private String filterReason;
    private Integer finalPosition;
    @Column(nullable = false) private boolean personalized;

    protected RecallCandidateTrace() { }
    public RecallCandidateTrace(String traceId, Long userId, String candidateId, String title,
                                String url, String urlHash, String broadCategory, String semanticTag,
                                LocalDateTime publishTime, double providerRankScore,
                                String recallSourcesJson, double recentScore, double semanticScore,
                                double explorationScore, double hotFreshScore, double freshnessScore,
                                double multiHitBonus, double exposurePenalty, double finalScore,
                                String matchedInterestTagsJson, String signalReasonsJson, boolean filtered,
                                String filterReason, Integer finalPosition, boolean personalized) {
        this.traceId = traceId; this.userId = userId; this.candidateId = candidateId;
        this.title = title; this.url = url; this.urlHash = urlHash; this.broadCategory = broadCategory;
        this.semanticTag = semanticTag; this.publishTime = publishTime;
        this.providerRankScore = providerRankScore; this.recallSourcesJson = recallSourcesJson;
        this.recentScore = recentScore; this.semanticScore = semanticScore;
        this.explorationScore = explorationScore; this.hotFreshScore = hotFreshScore;
        this.freshnessScore = freshnessScore; this.multiHitBonus = multiHitBonus;
        this.exposurePenalty = exposurePenalty; this.finalScore = finalScore;
        this.matchedInterestTagsJson = matchedInterestTagsJson; this.signalReasonsJson = signalReasonsJson;
        this.filtered = filtered; this.filterReason = filterReason;
        this.finalPosition = finalPosition; this.personalized = personalized;
    }
    public Long getId() { return id; }
    public String getTraceId() { return traceId; }
    public Long getUserId() { return userId; }
    public String getCandidateId() { return candidateId; }
    public String getTitle() { return title; }
    public String getUrl() { return url; }
    public String getUrlHash() { return urlHash; }
    public String getBroadCategory() { return broadCategory; }
    public String getSemanticTag() { return semanticTag; }
    public LocalDateTime getPublishTime() { return publishTime; }
    public double getProviderRankScore() { return providerRankScore; }
    public String getRecallSourcesJson() { return recallSourcesJson; }
    public double getRecentScore() { return recentScore; }
    public double getSemanticScore() { return semanticScore; }
    public double getExplorationScore() { return explorationScore; }
    public double getHotFreshScore() { return hotFreshScore; }
    public double getFreshnessScore() { return freshnessScore; }
    public double getMultiHitBonus() { return multiHitBonus; }
    public double getExposurePenalty() { return exposurePenalty; }
    public double getFinalScore() { return finalScore; }
    public String getMatchedInterestTagsJson() { return matchedInterestTagsJson; }
    public String getSignalReasonsJson() { return signalReasonsJson; }
    public boolean isFiltered() { return filtered; }
    public String getFilterReason() { return filterReason; }
    public Integer getFinalPosition() { return finalPosition; }
    public boolean isPersonalized() { return personalized; }
}
