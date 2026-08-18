package com.example.newsagent.repository;

import com.example.newsagent.entity.RecallCandidateTrace;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RecallCandidateTraceRepository extends JpaRepository<RecallCandidateTrace, Long> {
    List<RecallCandidateTrace> findByTraceIdAndUserIdOrderByFinalPositionAscIdAsc(String traceId, Long userId);
    void deleteByTraceIdIn(List<String> traceIds);
}
