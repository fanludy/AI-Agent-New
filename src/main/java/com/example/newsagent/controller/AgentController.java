package com.example.newsagent.controller;

import com.example.newsagent.agent.AgentRunCoordinator;
import com.example.newsagent.repository.AgentTraceRepository;
import com.example.newsagent.service.CurrentUserService;
import com.example.newsagent.service.RecommendationService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class AgentController {
    private final CurrentUserService currentUserService;
    private final AgentRunCoordinator coordinator;
    private final AgentTraceRepository traceRepository;
    private final RecommendationService recommendationService;

    public AgentController(CurrentUserService currentUserService, AgentRunCoordinator coordinator,
                           AgentTraceRepository traceRepository, RecommendationService recommendationService) {
        this.currentUserService = currentUserService;
        this.coordinator = coordinator;
        this.traceRepository = traceRepository;
        this.recommendationService = recommendationService;
    }

    @GetMapping("/agent")
    public String agent(Model model) {
        Long userId = currentUserService.require().getId();
        model.addAttribute("latestDecision", recommendationService.latest(userId).orElse(null));
        model.addAttribute("recentTraces", traceRepository.findTop50ByUserIdOrderByTimestampDescIdDesc(userId).stream().limit(8).toList());
        model.addAttribute("running", coordinator.isRunning());
        return "agent";
    }

    @PostMapping("/agent/run")
    public String run(RedirectAttributes attributes) {
        var result = coordinator.requestRun(currentUserService.require().getId(), "MANUAL");
        attributes.addFlashAttribute("agentStatus", result.status());
        attributes.addFlashAttribute("agentMessage", result.message());
        if (result.runId() != null && !result.runId().isBlank()) attributes.addFlashAttribute("runId", result.runId());
        return "redirect:/agent";
    }

    @GetMapping("/agent/traces")
    public String traces(@RequestParam(required = false) String runId, Model model) {
        Long userId = currentUserService.require().getId();
        var traces = runId == null || runId.isBlank()
                ? traceRepository.findTop50ByUserIdOrderByTimestampDescIdDesc(userId)
                : traceRepository.findByUserIdAndRunIdOrderByStepAscIdAsc(userId, runId);
        model.addAttribute("traces", traces);
        model.addAttribute("runId", runId);
        return "agent-traces";
    }
}
