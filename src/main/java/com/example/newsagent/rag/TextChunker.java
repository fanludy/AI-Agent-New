package com.example.newsagent.rag;

import com.example.newsagent.config.AppProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
public class TextChunker {
    private final AppProperties.Rag properties;

    public TextChunker(AppProperties appProperties) {
        this.properties = appProperties.getRag();
    }

    public List<String> split(String text) {
        List<String> chunks = new ArrayList<>();
        if (text == null) return chunks;
        String clean = text.replace("\r\n", "\n").replace('\r', '\n')
                .replaceAll("[ \\t]+", " ").replaceAll("\\n{3,}", "\n\n").trim();
        if (clean.isEmpty()) return chunks;
        if (clean.length() <= properties.getChunkSize()) return List.of(clean);

        int start = 0;
        while (start < clean.length()) {
            int end = Math.min(start + properties.getChunkSize(), clean.length());
            if (end < clean.length()) end = findNaturalEnd(clean, start, end);
            String chunk = clean.substring(start, end).trim();
            if (!chunk.isEmpty()) chunks.add(chunk);
            if (end >= clean.length()) break;
            int next = end - properties.getChunkOverlap();
            start = next <= start ? end : next;
        }
        return chunks;
    }

    private int findNaturalEnd(String text, int start, int expectedEnd) {
        int searchStart = Math.max(start, expectedEnd - properties.getNaturalBoundaryWindow());
        for (int i = expectedEnd - 1; i >= searchStart; i--) {
            char c = text.charAt(i);
            if (c == '。' || c == '！' || c == '？' || c == '\n') return i + 1;
        }
        return expectedEnd;
    }
}
