package com.example.newsagent.dto;

import java.time.LocalDateTime;

public record NewsItemDto(
        String title,
        String description,
        String content,
        String broadCategory,
        String semanticTag,
        String url,
        String source,
        LocalDateTime publishTime,
        String contentSource
) { }
