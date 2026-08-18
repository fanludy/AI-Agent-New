package com.example.newsagent.dto;

public record EvidenceDto(
        int rank,
        int chunkIndex,
        double similarity,
        String text,
        String sourceUrl,
        String articleTitle
) { }
