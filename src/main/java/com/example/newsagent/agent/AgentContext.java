package com.example.newsagent.agent;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class AgentContext {
    private final Long userId;
    private final String runId;
    private final String trigger;
    private final Map<String, Object> state = new ConcurrentHashMap<>();

    public AgentContext(Long userId, String runId, String trigger) {
        this.userId = userId;
        this.runId = runId;
        this.trigger = trigger;
    }

    public Long userId() { return userId; }
    public String runId() { return runId; }
    public String trigger() { return trigger; }
    public Map<String, Object> state() { return state; }
}
