package com.example.newsagent.recommendation;

import com.example.newsagent.dto.NewsItemDto;

import java.util.Set;
import java.time.Instant;

/** 仅供后端解释、调试和后续曝光评估使用；普通 news.html 仍只展示 NewsItemDto。 */
public record FeedItem(
        int position,
        String candidateId,
        NewsItemDto news,
        boolean personalized,
        Set<RecallSource> recallSources,
        Set<String> matchedInterests,
        double finalScore,
        Instant shownAt
) { }
