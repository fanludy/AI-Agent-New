package com.example.newsagent.repository;

import com.example.newsagent.entity.RecallRunTrace;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface RecallRunTraceRepository extends JpaRepository<RecallRunTrace, Long> {
    List<RecallRunTrace> findTop50ByUserIdOrderByCreatedAtDescIdDesc(Long userId);
    List<RecallRunTrace> findTop50ByUserIdAndTriggerInOrderByCreatedAtDescIdDesc(Long userId, List<String> triggers);
    Optional<RecallRunTrace> findByTraceIdAndUserId(String traceId, Long userId);
    Optional<RecallRunTrace> findTopByUserIdAndSelectedCategoryOrderByCreatedAtDescIdDesc(Long userId, String category);
    List<RecallRunTrace> findByCreatedAtBefore(LocalDateTime cutoff);
}
