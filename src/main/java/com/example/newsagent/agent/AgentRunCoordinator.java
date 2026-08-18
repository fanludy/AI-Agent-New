package com.example.newsagent.agent;

import com.example.newsagent.config.AppProperties;
import com.example.newsagent.dto.AgentRunResult;
import com.example.newsagent.service.RecommendationService;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicBoolean;

@Service
public class AgentRunCoordinator {
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final AgentOrchestrator orchestrator;
    private final RecommendationService recommendationService;
    private final AppProperties.Agent properties;

    public AgentRunCoordinator(AgentOrchestrator orchestrator, RecommendationService recommendationService, AppProperties appProperties) {
        this.orchestrator = orchestrator;
        this.recommendationService = recommendationService;
        this.properties = appProperties.getAgent();
    }

    public AgentRunResult requestRun(Long userId, String trigger) {
        if (!running.compareAndSet(false, true)) return new AgentRunResult("BUSY", "", "Agent 正在运行，请稍后再试");
        try {
            var latest = recommendationService.latest(userId);
            if (latest.isPresent()) {
                long elapsed = Duration.between(latest.get().getCreatedAt(), LocalDateTime.now()).toMinutes();
                if (elapsed < properties.getCooldownMinutes()) {
                    long remaining = properties.getCooldownMinutes() - elapsed;
                    return new AgentRunResult("COOLDOWN", latest.get().getRunId(), "Agent 仍在冷却期，约 " + remaining + " 分钟后可再次运行");
                }
            }
            AgentOrchestrator.RunOutcome outcome = orchestrator.run(userId, trigger);
            return new AgentRunResult(outcome.success() ? "SUCCESS" : "ERROR", outcome.runId(), outcome.finalText());
        } finally {
            running.set(false);
        }
    }

    public boolean isRunning() { return running.get(); }
}
