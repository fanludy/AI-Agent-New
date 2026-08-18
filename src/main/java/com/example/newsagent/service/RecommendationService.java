package com.example.newsagent.service;

import com.example.newsagent.entity.RecommendationDecision;
import com.example.newsagent.repository.RecommendationDecisionRepository;
import com.example.newsagent.recommendation.CandidateNews;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
public class RecommendationService {
    private final RecommendationDecisionRepository repository;
    private final ObjectMapper mapper;

    public RecommendationService(RecommendationDecisionRepository repository, ObjectMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    @Transactional
    public RecommendationDecision save(Long userId, String runId, String content) {
        return repository.save(new RecommendationDecision(userId, runId, content));
    }

    @Transactional
    public RecommendationDecision save(Long userId, String runId, String content, CandidateNews selected) {
        if (selected == null) return save(userId, runId, content);
        String scores;
        try {
            java.util.Map<String, Double> breakdown = new java.util.LinkedHashMap<>();
            selected.sourceScores().forEach((source, score) -> breakdown.put(source.name(), score));
            breakdown.put("FRESHNESS", selected.freshnessScore());
            breakdown.put("EXPOSURE_PENALTY", selected.exposurePenalty());
            breakdown.put("FINAL", selected.finalScore());
            scores = mapper.writeValueAsString(breakdown);
        } catch (Exception e) {
            scores = "{}";
        }
        String sources = selected.recallSources().stream().map(Enum::name).collect(java.util.stream.Collectors.joining(", "));
        String interests = String.join(", ", selected.matchedInterests());
        return repository.save(new RecommendationDecision(userId, runId, content, selected.candidateId(),
                selected.news().title(), selected.news().url(), sources, interests, scores));
    }

    public Optional<RecommendationDecision> latest(Long userId) {
        return repository.findFirstByUserIdOrderByCreatedAtDesc(userId);
    }
}
