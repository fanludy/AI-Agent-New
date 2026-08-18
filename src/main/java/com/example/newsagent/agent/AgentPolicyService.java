package com.example.newsagent.agent;

import com.example.newsagent.config.AppProperties;
import com.example.newsagent.service.NotificationService;
import org.springframework.stereotype.Service;

import java.time.LocalTime;

@Service
public class AgentPolicyService {
    private final AppProperties.Policy properties;
    private final NotificationService notificationService;

    public AgentPolicyService(AppProperties appProperties, NotificationService notificationService) {
        this.properties = appProperties.getPolicy();
        this.notificationService = notificationService;
    }

    public PolicyDecision check(Long userId) {
        LocalTime now = LocalTime.now();
        if (isQuiet(now)) {
            return new PolicyDecision(false, "当前处于安静时段（" + properties.getQuietStart() + "–" + properties.getQuietEnd() + "），暂不发送主动通知。");
        }
        long count = notificationService.todayCount(userId);
        if (count >= properties.getMaxDailyNotifications()) {
            return new PolicyDecision(false, "今日主动通知已达到上限（" + properties.getMaxDailyNotifications() + " 条）。");
        }
        return new PolicyDecision(true, "允许发送通知");
    }

    private boolean isQuiet(LocalTime now) {
        LocalTime start = properties.getQuietStart();
        LocalTime end = properties.getQuietEnd();
        if (start.equals(end)) return false;
        if (start.isBefore(end)) return !now.isBefore(start) && now.isBefore(end);
        return !now.isBefore(start) || now.isBefore(end);
    }

    public AppProperties.Policy properties() { return properties; }
    public record PolicyDecision(boolean allowed, String reason) { }
}
