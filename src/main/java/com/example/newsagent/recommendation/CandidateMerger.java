package com.example.newsagent.recommendation;

import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Component
public class CandidateMerger {
    private static final Set<String> TRACKING_PARAMS = Set.of("from", "source", "spm", "ref", "referrer");

    public List<CandidateNews> merge(List<CandidateNews> candidates) {
        Map<String, CandidateNews> byUrl = new LinkedHashMap<>();
        Map<String, CandidateNews> byTitle = new LinkedHashMap<>();
        List<CandidateNews> merged = new ArrayList<>();
        for (CandidateNews candidate : candidates == null ? List.<CandidateNews>of() : candidates) {
            if (candidate == null || candidate.news() == null) continue;
            String urlKey = normalizeUrl(candidate.news().url());
            String titleKey = normalizeTitle(candidate.news().title());
            CandidateNews existing = !urlKey.isBlank() ? byUrl.get(urlKey) : null;
            if (existing == null && !titleKey.isBlank()) existing = byTitle.get(titleKey);
            if (existing == null) {
                existing = candidate.copy();
                merged.add(existing);
            } else {
                existing.merge(candidate);
            }
            if (!urlKey.isBlank()) byUrl.put(urlKey, existing);
            if (!titleKey.isBlank()) byTitle.put(titleKey, existing);
        }
        merged.forEach(candidate -> candidate.candidateId(CandidateIds.from(candidate.news())));
        return List.copyOf(merged);
    }

    public static String normalizeUrl(String raw) {
        if (raw == null || raw.isBlank()) return "";
        String value = raw.trim();
        try {
            URI uri = URI.create(value);
            if (uri.getScheme() == null || (!"http".equalsIgnoreCase(uri.getScheme())
                    && !"https".equalsIgnoreCase(uri.getScheme()))) {
                int fragment = value.indexOf('#');
                return (fragment >= 0 ? value.substring(0, fragment) : value).toLowerCase(Locale.ROOT);
            }
            List<String> kept = new ArrayList<>();
            if (uri.getRawQuery() != null) {
                for (String pair : uri.getRawQuery().split("&")) {
                    String rawName = pair.contains("=") ? pair.substring(0, pair.indexOf('=')) : pair;
                    String name = URLDecoder.decode(rawName, StandardCharsets.UTF_8).toLowerCase(Locale.ROOT);
                    if (!name.startsWith("utm_") && !TRACKING_PARAMS.contains(name)) kept.add(pair);
                }
            }
            String query = kept.isEmpty() ? null : String.join("&", kept);
            String path = uri.getPath() == null || uri.getPath().isBlank() ? "/" : uri.getPath().replaceAll("/+$", "");
            if (path.isBlank()) path = "/";
            return new URI(uri.getScheme().toLowerCase(Locale.ROOT), uri.getUserInfo(),
                    uri.getHost() == null ? null : uri.getHost().toLowerCase(Locale.ROOT), uri.getPort(),
                    path, query, null).toString();
        } catch (Exception ignored) {
            int fragment = value.indexOf('#');
            return (fragment >= 0 ? value.substring(0, fragment) : value).toLowerCase(Locale.ROOT);
        }
    }

    public static String normalizeTitle(String raw) {
        return raw == null ? "" : raw.toLowerCase(Locale.ROOT)
                .replaceAll("[\\p{P}\\p{S}\\s]+", "").trim();
    }
}
