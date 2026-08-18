package com.example.newsagent.service;

import com.example.newsagent.entity.WebNotification;
import com.example.newsagent.repository.WebNotificationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
public class NotificationService {
    private final WebNotificationRepository repository;

    public NotificationService(WebNotificationRepository repository) { this.repository = repository; }

    @Transactional
    public WebNotification create(Long userId, String title, String content, String url) {
        return repository.save(new WebNotification(userId, title, content, url));
    }

    public List<WebNotification> list(Long userId) { return repository.findAllByUserIdOrderByCreatedAtDesc(userId); }
    public long unreadCount(Long userId) { return repository.countByUserIdAndReadFlagFalse(userId); }
    public long todayCount(Long userId) {
        return repository.countByUserIdAndCreatedAtBetween(userId, LocalDate.now().atStartOfDay(), LocalDate.now().plusDays(1).atStartOfDay());
    }

    @Transactional
    public void markRead(Long userId, Long id) {
        WebNotification notification = repository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new IllegalArgumentException("通知不存在"));
        notification.markRead();
        repository.save(notification);
    }
}
