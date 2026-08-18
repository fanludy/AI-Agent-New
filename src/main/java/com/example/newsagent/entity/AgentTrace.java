package com.example.newsagent.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "agent_traces", indexes = {
        @Index(name = "idx_trace_user_run", columnList = "userId,runId"),
        @Index(name = "idx_trace_time", columnList = "timestamp")
})
public class AgentTrace {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, length = 64)
    private String runId;
    @Column(nullable = false)
    private Long userId;
    @Column(nullable = false)
    private int step;
    @Column(nullable = false, length = 64)
    private String toolName;
    @Column(nullable = false, length = 1400)
    private String inputSummary;
    @Column(nullable = false, length = 1400)
    private String outputSummary;
    @Column(nullable = false)
    private long latencyMs;
    @Column(nullable = false)
    private boolean success;
    @Column(nullable = false)
    private LocalDateTime timestamp;

    protected AgentTrace() { }

    public AgentTrace(String runId, Long userId, int step, String toolName, String inputSummary,
                      String outputSummary, long latencyMs, boolean success) {
        this.runId = runId;
        this.userId = userId;
        this.step = step;
        this.toolName = toolName;
        this.inputSummary = inputSummary;
        this.outputSummary = outputSummary;
        this.latencyMs = latencyMs;
        this.success = success;
        this.timestamp = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public String getRunId() { return runId; }
    public Long getUserId() { return userId; }
    public int getStep() { return step; }
    public String getToolName() { return toolName; }
    public String getInputSummary() { return inputSummary; }
    public String getOutputSummary() { return outputSummary; }
    public long getLatencyMs() { return latencyMs; }
    public boolean isSuccess() { return success; }
    public LocalDateTime getTimestamp() { return timestamp; }
}
