package com.example.newsagent.recommendation;

import java.time.LocalDateTime;

public record InterestProfileEntry(
        String tag,
        String broadCategory,
        int readCount,
        LocalDateTime lastReadAt,
        double recencyWeight,
        double finalWeight
) { }
