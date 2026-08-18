package com.example.newsagent.repository;

import com.example.newsagent.entity.WebNotification;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface WebNotificationRepository extends JpaRepository<WebNotification, Long> {
    List<WebNotification> findAllByUserIdOrderByCreatedAtDesc(Long userId);
    long countByUserIdAndReadFlagFalse(Long userId);
    long countByUserIdAndCreatedAtBetween(Long userId, LocalDateTime start, LocalDateTime end);
    Optional<WebNotification> findByIdAndUserId(Long id, Long userId);
}
