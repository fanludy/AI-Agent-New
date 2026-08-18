package com.example.newsagent.config;

import com.example.newsagent.service.CurrentUserService;
import com.example.newsagent.service.NotificationService;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import java.util.Map;

@ControllerAdvice
public class GlobalModelAdvice {
    private final CurrentUserService currentUserService;
    private final NotificationService notificationService;

    public GlobalModelAdvice(CurrentUserService currentUserService, NotificationService notificationService) {
        this.currentUserService = currentUserService;
        this.notificationService = notificationService;
    }

    @ModelAttribute("sessionInfo")
    public Map<String, Object> sessionInfo() {
        return currentUserService.optional()
                .<Map<String, Object>>map(user -> Map.of("phone", user.getPhone(), "unread", notificationService.unreadCount(user.getId())))
                .orElseGet(() -> Map.of("phone", "", "unread", 0L));
    }
}
