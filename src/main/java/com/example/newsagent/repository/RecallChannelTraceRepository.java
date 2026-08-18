package com.example.newsagent.repository;

import com.example.newsagent.entity.RecallChannelTrace;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RecallChannelTraceRepository extends JpaRepository<RecallChannelTrace, Long> {
    List<RecallChannelTrace> findByTraceIdAndUserIdOrderByIdAsc(String traceId, Long userId);
    void deleteByTraceIdIn(List<String> traceIds);
}
