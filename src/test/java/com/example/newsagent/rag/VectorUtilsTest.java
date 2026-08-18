package com.example.newsagent.rag;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class VectorUtilsTest {

    @Test
    void calculatesCosineSimilarityAndRejectsInvalidVectors() {
        assertThat(VectorUtils.cosineSimilarity(List.of(1.0, 0.0), List.of(1.0, 0.0))).isEqualTo(1.0);
        assertThat(VectorUtils.cosineSimilarity(List.of(1.0, 0.0), List.of(0.0, 1.0))).isEqualTo(0.0);
        assertThat(VectorUtils.cosineSimilarity(List.of(1.0), List.of(1.0, 2.0))).isEqualTo(0.0);
        assertThat(VectorUtils.cosineSimilarity(List.of(0.0, 0.0), List.of(1.0, 2.0))).isEqualTo(0.0);
    }
}
