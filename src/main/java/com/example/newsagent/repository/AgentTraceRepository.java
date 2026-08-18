package com.example.newsagent.repository;

import com.example.newsagent.entity.AgentTrace;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AgentTraceRepository extends JpaRepository<AgentTrace, Long> {
    List<AgentTrace> findByUserIdAndRunIdOrderByStepAscIdAsc(Long userId, String runId);
    List<AgentTrace> findTop50ByUserIdOrderByTimestampDescIdDesc(Long userId);
}
