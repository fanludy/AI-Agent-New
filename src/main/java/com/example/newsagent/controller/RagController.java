package com.example.newsagent.controller;

import com.example.newsagent.dto.AnalysisResponse;
import com.example.newsagent.dto.RagResponse;
import com.example.newsagent.rag.RagService;
import com.example.newsagent.service.AnalysisService;
import com.example.newsagent.service.CurrentUserService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class RagController {
    private final RagService ragService;
    private final AnalysisService analysisService;
    private final CurrentUserService currentUserService;

    public RagController(RagService ragService, AnalysisService analysisService, CurrentUserService currentUserService) {
        this.ragService = ragService;
        this.analysisService = analysisService;
        this.currentUserService = currentUserService;
    }

    @PostMapping("/api/rag/ask")
    public ResponseEntity<RagResponse> ask(@RequestBody AskRequest request) {
        return ResponseEntity.ok(ragService.ask(currentUserService.require().getId(), request.url(), request.question()));
    }

    @PostMapping("/api/memory/echo")
    public ResponseEntity<AnalysisResponse> memory(@RequestBody UrlRequest request) {
        return ResponseEntity.ok(ragService.memoryEcho(currentUserService.require().getId(), request.url()));
    }

    @PostMapping("/api/stance-prism")
    public ResponseEntity<AnalysisResponse> stance(@RequestBody UrlRequest request) {
        return ResponseEntity.ok(analysisService.stancePrism(request.url()));
    }

    @PostMapping("/api/butterfly")
    public ResponseEntity<AnalysisResponse> butterfly(@RequestBody UrlRequest request) {
        return ResponseEntity.ok(analysisService.butterfly(request.url()));
    }

    public record AskRequest(String url, String question) { }
    public record UrlRequest(String url) { }
}
