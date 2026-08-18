package com.example.newsagent.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "recall_run_traces", indexes = {
        @Index(name = "idx_recall_run_user_time", columnList = "userId,createdAt"),
        @Index(name = "idx_recall_run_parent", columnList = "userId,parentRunId")
}, uniqueConstraints = @UniqueConstraint(name = "uk_recall_run_trace_id", columnNames = "traceId"))
public class RecallRunTrace {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, length = 64) private String traceId;
    @Column(nullable = false) private Long userId;
    @Column(length = 64) private String parentRunId;
    @Column(nullable = false, length = 32) private String trigger;
    @Column(nullable = false, length = 24) private String selectedCategory;
    @Column(nullable = false) private LocalDateTime createdAt;
    @Column(nullable = false) private int naturalPoolSize;
    @Column(nullable = false) private int recentRecallCount;
    @Column(nullable = false) private int semanticRecallCount;
    @Column(nullable = false) private int explorationRecallCount;
    @Column(nullable = false) private int hotFreshRecallCount;
    @Column(nullable = false) private int mergedCount;
    @Column(nullable = false) private int blockedFilteredCount;
    @Column(nullable = false) private int recentReadFilteredCount;
    @Column(nullable = false) private int personalizedCount;
    @Column(nullable = false) private int naturalFillCount;
    @Column(nullable = false) private int finalFeedCount;
    @Column(nullable = false) private int recentlyReadUrlCount;
    @Column(nullable = false) private long totalLatencyMs;
    @Column(nullable = false, length = 32) private String status;
    @Column(columnDefinition = "TEXT") private String interestSnapshotJson;
    @Column(columnDefinition = "TEXT") private String blockedSnapshotJson;
    @Column(columnDefinition = "TEXT") private String interestChangeJson;
    @Column(columnDefinition = "TEXT") private String contextJson;

    protected RecallRunTrace() { }

    public RecallRunTrace(String traceId, Long userId, String parentRunId, String trigger,
                          String selectedCategory, LocalDateTime createdAt, int naturalPoolSize,
                          int recentRecallCount, int semanticRecallCount, int explorationRecallCount,
                          int hotFreshRecallCount, int mergedCount, int blockedFilteredCount,
                          int recentReadFilteredCount, int personalizedCount, int naturalFillCount,
                          int finalFeedCount, int recentlyReadUrlCount, long totalLatencyMs, String status,
                          String interestSnapshotJson, String blockedSnapshotJson,
                          String interestChangeJson, String contextJson) {
        this.traceId = traceId;
        this.userId = userId;
        this.parentRunId = parentRunId;
        this.trigger = trigger;
        this.selectedCategory = selectedCategory;
        this.createdAt = createdAt;
        this.naturalPoolSize = naturalPoolSize;
        this.recentRecallCount = recentRecallCount;
        this.semanticRecallCount = semanticRecallCount;
        this.explorationRecallCount = explorationRecallCount;
        this.hotFreshRecallCount = hotFreshRecallCount;
        this.mergedCount = mergedCount;
        this.blockedFilteredCount = blockedFilteredCount;
        this.recentReadFilteredCount = recentReadFilteredCount;
        this.personalizedCount = personalizedCount;
        this.naturalFillCount = naturalFillCount;
        this.finalFeedCount = finalFeedCount;
        this.recentlyReadUrlCount = recentlyReadUrlCount;
        this.totalLatencyMs = totalLatencyMs;
        this.status = status;
        this.interestSnapshotJson = interestSnapshotJson;
        this.blockedSnapshotJson = blockedSnapshotJson;
        this.interestChangeJson = interestChangeJson;
        this.contextJson = contextJson;
    }

    public Long getId() { return id; }
    public String getTraceId() { return traceId; }
    public Long getUserId() { return userId; }
    public String getParentRunId() { return parentRunId; }
    public String getTrigger() { return trigger; }
    public String getSelectedCategory() { return selectedCategory; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public int getNaturalPoolSize() { return naturalPoolSize; }
    public int getRecentRecallCount() { return recentRecallCount; }
    public int getSemanticRecallCount() { return semanticRecallCount; }
    public int getExplorationRecallCount() { return explorationRecallCount; }
    public int getHotFreshRecallCount() { return hotFreshRecallCount; }
    public int getMergedCount() { return mergedCount; }
    public int getBlockedFilteredCount() { return blockedFilteredCount; }
    public int getRecentReadFilteredCount() { return recentReadFilteredCount; }
    public int getPersonalizedCount() { return personalizedCount; }
    public int getNaturalFillCount() { return naturalFillCount; }
    public int getFinalFeedCount() { return finalFeedCount; }
    public int getRecentlyReadUrlCount() { return recentlyReadUrlCount; }
    public long getTotalLatencyMs() { return totalLatencyMs; }
    public String getStatus() { return status; }
    public String getInterestSnapshotJson() { return interestSnapshotJson; }
    public String getBlockedSnapshotJson() { return blockedSnapshotJson; }
    public String getInterestChangeJson() { return interestChangeJson; }
    public String getContextJson() { return contextJson; }
}
