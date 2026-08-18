package com.example.newsagent.controller;

import com.example.newsagent.agent.AgentPolicyService;
import com.example.newsagent.config.AppProperties;
import com.example.newsagent.service.CurrentUserService;
import com.example.newsagent.service.PreferenceService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class ProfileController {
    private final CurrentUserService currentUserService;
    private final PreferenceService preferenceService;
    private final AppProperties properties;
    private final AgentPolicyService policyService;

    public ProfileController(CurrentUserService currentUserService, PreferenceService preferenceService,
                             AppProperties properties, AgentPolicyService policyService) {
        this.currentUserService = currentUserService;
        this.preferenceService = preferenceService;
        this.properties = properties;
        this.policyService = policyService;
    }

    @GetMapping("/profile")
    public String profile(Model model) {
        var user = currentUserService.require();
        model.addAttribute("user", user);
        model.addAttribute("preferences", preferenceService.blocked(user.getId()));
        model.addAttribute("agentConfig", properties.getAgent());
        model.addAttribute("policyConfig", policyService.properties());
        return "profile";
    }

    @PostMapping("/profile/preferences/clear")
    public String clearPreferences(RedirectAttributes attributes) {
        preferenceService.clear(currentUserService.require().getId());
        attributes.addFlashAttribute("success", "负向偏好已清空");
        return "redirect:/profile";
    }
}
