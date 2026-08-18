package com.example.newsagent.controller;

import com.example.newsagent.service.*;
import com.example.newsagent.recommendation.RecallTrigger;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class HomeController {
    private final CurrentUserService currentUserService;
    private final NewsService newsService;
    private final MemoryService memoryService;
    private final RecommendationService recommendationService;
    private final NotificationService notificationService;

    public HomeController(CurrentUserService currentUserService, NewsService newsService, MemoryService memoryService,
                          RecommendationService recommendationService, NotificationService notificationService) {
        this.currentUserService = currentUserService;
        this.newsService = newsService;
        this.memoryService = memoryService;
        this.recommendationService = recommendationService;
        this.notificationService = notificationService;
    }

    @GetMapping("/")
    public String home(Model model) {
        var user = currentUserService.require();
        try { model.addAttribute("recommendations", newsService.list(user.getId(), "全部", 1,
                false, RecallTrigger.HOME_PAGE).stream().limit(3).toList()); }
        catch (Exception e) { model.addAttribute("featureWarning", e.getMessage()); model.addAttribute("recommendations", java.util.List.of()); }
        model.addAttribute("recentTags", memoryService.recentTags(user.getId()));
        model.addAttribute("latestDecision", recommendationService.latest(user.getId()).orElse(null));
        model.addAttribute("notifications", notificationService.list(user.getId()).stream().limit(3).toList());
        return "index";
    }
}
