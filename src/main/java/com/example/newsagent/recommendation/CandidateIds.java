package com.example.newsagent.recommendation;

import com.example.newsagent.dto.NewsItemDto;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

public final class CandidateIds {
    private CandidateIds() { }

    public static String from(NewsItemDto news) {
        String material = CandidateMerger.normalizeUrl(news.url()) + "\n" + CandidateMerger.normalizeTitle(news.title());
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(material.getBytes(StandardCharsets.UTF_8))).substring(0, 24);
        } catch (Exception e) {
            throw new IllegalStateException("无法生成候选 ID", e);
        }
    }
}
