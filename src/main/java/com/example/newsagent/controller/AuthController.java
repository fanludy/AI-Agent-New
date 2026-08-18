package com.example.newsagent.controller;

import com.example.newsagent.service.UserService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class AuthController {
    private final UserService userService;

    public AuthController(UserService userService) { this.userService = userService; }

    @GetMapping("/login")
    public String login() { return "login"; }

    @GetMapping("/register")
    public String registerPage() { return "register"; }

    @PostMapping("/register")
    public String register(@RequestParam String phone, @RequestParam String password,
                           @RequestParam String confirmPassword, Model model, RedirectAttributes redirectAttributes) {
        try {
            userService.register(phone, password, confirmPassword);
            redirectAttributes.addFlashAttribute("success", "注册成功，请使用手机号登录");
            return "redirect:/login";
        } catch (IllegalArgumentException e) {
            model.addAttribute("error", e.getMessage());
            model.addAttribute("phone", phone);
            return "register";
        }
    }
}
