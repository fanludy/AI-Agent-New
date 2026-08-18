package com.example.newsagent.repository;

import com.example.newsagent.entity.RecommendationExposure;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;

public interface RecommendationExposureRepository extends JpaRepository<RecommendationExposure, Long> {
    void deleteByShownAtBefore(LocalDateTime cutoff);
}
