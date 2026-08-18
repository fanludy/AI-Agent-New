package com.example.newsagent.controller;

import com.example.newsagent.service.CurrentUserService;
import com.example.newsagent.service.RecommendationService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class RecommendationController {
    private final CurrentUserService currentUserService;
    private final RecommendationService recommendationService;

    public RecommendationController(CurrentUserService currentUserService, RecommendationService recommendationService) {
        this.currentUserService = currentUserService;
        this.recommendationService = recommendationService;
    }

    @GetMapping("/recommendation/explanation")
    public String explanation(Model model) {
        model.addAttribute("decision", recommendationService.latest(currentUserService.require().getId()).orElse(null));
        return "recommendation-explanation";
    }
}
