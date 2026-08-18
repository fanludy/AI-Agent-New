package com.example.newsagent.service;

import com.example.newsagent.entity.UserAccount;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class CurrentUserService {
    private final UserService userService;

    public CurrentUserService(UserService userService) { this.userService = userService; }

    public UserAccount require() {
        return optional().orElseThrow(() -> new IllegalStateException("请先登录"));
    }

    public Optional<UserAccount> optional() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated() || authentication instanceof AnonymousAuthenticationToken) {
            return Optional.empty();
        }
        return Optional.of(userService.findByPhone(authentication.getName()));
    }
}
