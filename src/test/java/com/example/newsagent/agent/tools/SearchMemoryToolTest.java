package com.example.newsagent.agent.tools;

import com.example.newsagent.agent.AgentContext;
import com.example.newsagent.config.AppProperties;
import com.example.newsagent.dto.NewsItemDto;
import com.example.newsagent.rag.ChunkRetriever;
import com.example.newsagent.recommendation.CandidateNews;
import com.example.newsagent.recommendation.RecallSource;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SearchMemoryToolTest {
    @Test
    void noMatchKeepsRecallCandidatesAndUsesSelectedCandidateTopic() {
        ChunkRetriever retriever = mock(ChunkRetriever.class);
        AppProperties properties = new AppProperties();
        ObjectMapper mapper = new ObjectMapper();
        SearchMemoryTool tool = new SearchMemoryTool(retriever, properties, mapper);
        AgentContext context = new AgentContext(1L, "run-memory", "manual");
        NewsItemDto news = new NewsItemDto("候选", "摘要", "", "科技", "AI Agent",
                "https://example.test/ai", "测试", LocalDateTime.now(), "REMOTE_DESCRIPTION");
        CandidateNews candidate = CandidateNews.recalled(news, RecallSource.RECENT_INTEREST, 0.9, "AI Agent");
        candidate.candidateId("candidate-ai");
        context.state().put(RecallNewsCandidatesTool.STATE_CANDIDATE_NEWS,
                Map.of("candidate-ai", news));
        context.state().put(RecallNewsCandidatesTool.STATE_CANDIDATE_METADATA,
                Map.of("candidate-ai", candidate));
        when(retriever.searchAll(1L, "AI Agent", properties.getRag().getAgentMemoryTopK(),
                properties.getRag().getAgentMemoryMinSimilarity(), true)).thenReturn(List.of());

        var arguments = mapper.createObjectNode().put("query", "科技 股票 经济")
                .put("candidateId", "candidate-ai");
        var result = tool.execute(context, arguments);

        assertThat(result.path("status").asText()).isEqualTo("no_match");
        assertThat(result.path("query").asText()).isEqualTo("AI Agent");
        assertThat(context.state().get(RecallNewsCandidatesTool.STATE_CANDIDATE_NEWS))
                .isEqualTo(Map.of("candidate-ai", news));
        verify(retriever).searchAll(1L, "AI Agent", properties.getRag().getAgentMemoryTopK(),
                properties.getRag().getAgentMemoryMinSimilarity(), true);
    }
}
