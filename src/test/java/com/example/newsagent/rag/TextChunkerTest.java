package com.example.newsagent.rag;

import com.example.newsagent.config.AppProperties;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class TextChunkerTest {

    @Test
    void splitsWithConfiguredSizeAndOverlap() {
        AppProperties properties = new AppProperties();
        properties.getRag().setChunkSize(10);
        properties.getRag().setChunkOverlap(2);
        properties.getRag().setNaturalBoundaryWindow(3);
        TextChunker chunker = new TextChunker(properties);

        List<String> chunks = chunker.split("abcdefghijABCDEFGHIJ");

        assertThat(chunks).containsExactly("abcdefghij", "ijABCDEFGH", "GHIJ");
        assertThat(chunks).allMatch(chunk -> chunk.length() <= 10);
        assertThat(chunks.get(0)).endsWith(chunks.get(1).substring(0, 2));
    }

    @Test
    void prefersNaturalBoundaryNearChunkEnd() {
        AppProperties properties = new AppProperties();
        properties.getRag().setChunkSize(8);
        properties.getRag().setChunkOverlap(2);
        properties.getRag().setNaturalBoundaryWindow(5);

        List<String> chunks = new TextChunker(properties).split("第一句话结束。第二句话继续扩展。第三句。");

        assertThat(chunks).hasSizeGreaterThan(1);
        assertThat(chunks.get(0)).endsWith("。");
    }
}
