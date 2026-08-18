package com.example.newsagent.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "recall_channel_traces", indexes = {
        @Index(name = "idx_recall_channel_trace", columnList = "traceId,userId")
})
public class RecallChannelTrace {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(nullable = false, length = 64) private String traceId;
    @Column(nullable = false) private Long userId;
    @Column(nullable = false, length = 32) private String source;
    @Column(nullable = false, length = 24) private String status;
    @Column(nullable = false) private long latencyMs;
    @Column(nullable = false) private int candidateCount;
    @Column(columnDefinition = "TEXT") private String inputSummaryJson;
    @Column(length = 160) private String failureType;
    @Column(columnDefinition = "TEXT") private String failureMessage;

    protected RecallChannelTrace() { }
    public RecallChannelTrace(String traceId, Long userId, String source, String status,
                              long latencyMs, int candidateCount, String inputSummaryJson,
                              String failureType, String failureMessage) {
        this.traceId = traceId; this.userId = userId; this.source = source; this.status = status;
        this.latencyMs = latencyMs; this.candidateCount = candidateCount;
        this.inputSummaryJson = inputSummaryJson; this.failureType = failureType;
        this.failureMessage = failureMessage;
    }
    public Long getId() { return id; }
    public String getTraceId() { return traceId; }
    public Long getUserId() { return userId; }
    public String getSource() { return source; }
    public String getStatus() { return status; }
    public long getLatencyMs() { return latencyMs; }
    public int getCandidateCount() { return candidateCount; }
    public String getInputSummaryJson() { return inputSummaryJson; }
    public String getFailureType() { return failureType; }
    public String getFailureMessage() { return failureMessage; }
}
