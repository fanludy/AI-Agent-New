package com.example.newsagent.controller;

import com.example.newsagent.service.CurrentUserService;
import com.example.newsagent.service.RecommendationTraceService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

@Controller
public class RecommendationTraceController {
    private final CurrentUserService currentUserService;
    private final RecommendationTraceService traceService;

    public RecommendationTraceController(CurrentUserService currentUserService,
                                         RecommendationTraceService traceService) {
        this.currentUserService = currentUserService;
        this.traceService = traceService;
    }

    @GetMapping("/recommendation/recall")
    public String dashboard(@RequestParam(defaultValue = "ALL") String scope, Model model) {
        Long userId = currentUserService.require().getId();
        model.addAttribute("dashboard", traceService.dashboard(userId, scope));
        return "recall-dashboard";
    }

    @GetMapping("/recommendation/recall/{traceId}")
    public String detail(@PathVariable String traceId, Model model) {
        Long userId = currentUserService.require().getId();
        model.addAttribute("detail", traceService.detail(userId, traceId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Recall Trace 不存在")));
        return "recall-detail";
    }
}
