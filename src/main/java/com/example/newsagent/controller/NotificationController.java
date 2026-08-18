package com.example.newsagent.controller;

import com.example.newsagent.service.CurrentUserService;
import com.example.newsagent.service.NotificationService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class NotificationController {
    private final CurrentUserService currentUserService;
    private final NotificationService notificationService;

    public NotificationController(CurrentUserService currentUserService, NotificationService notificationService) {
        this.currentUserService = currentUserService;
        this.notificationService = notificationService;
    }

    @GetMapping("/notifications")
    public String notifications(Model model) {
        model.addAttribute("notifications", notificationService.list(currentUserService.require().getId()));
        return "notifications";
    }

    @PostMapping("/notifications/read")
    public String markRead(@RequestParam Long id) {
        notificationService.markRead(currentUserService.require().getId(), id);
        return "redirect:/notifications";
    }
}
