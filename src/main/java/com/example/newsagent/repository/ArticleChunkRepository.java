package com.example.newsagent.repository;

import com.example.newsagent.entity.ArticleChunk;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ArticleChunkRepository extends JpaRepository<ArticleChunk, Long> {
    List<ArticleChunk> findByUserIdAndSourceUrlOrderByChunkIndexAsc(Long userId, String sourceUrl);
    List<ArticleChunk> findAllByUserIdOrderByCreatedAtDesc(Long userId);
    long countByUserIdAndSourceUrl(Long userId, String sourceUrl);
    void deleteByUserIdAndSourceUrl(Long userId, String sourceUrl);
}
