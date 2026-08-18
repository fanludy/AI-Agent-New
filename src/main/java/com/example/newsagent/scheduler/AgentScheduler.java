package com.example.newsagent.scheduler;

import com.example.newsagent.agent.AgentRunCoordinator;
import com.example.newsagent.config.AppProperties;
import com.example.newsagent.repository.UserAccountRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class AgentScheduler {
    private final AppProperties.Agent properties;
    private final UserAccountRepository userRepository;
    private final AgentRunCoordinator coordinator;

    public AgentScheduler(AppProperties appProperties, UserAccountRepository userRepository, AgentRunCoordinator coordinator) {
        this.properties = appProperties.getAgent();
        this.userRepository = userRepository;
        this.coordinator = coordinator;
    }

    @Scheduled(cron = "${app.agent.cron:0 0 */12 * * *}")
    public void runScheduledAgent() {
        if (!properties.isSchedulerEnabled()) return;
        userRepository.findAllByEnabledTrueOrderByIdAsc()
                .forEach(user -> coordinator.requestRun(user.getId(), "SCHEDULED"));
    }
}
