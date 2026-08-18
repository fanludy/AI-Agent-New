package com.example.newsagent.service;

import com.example.newsagent.entity.UserAccount;
import com.example.newsagent.repository.UserAccountRepository;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {
    private final UserAccountRepository repository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserAccountRepository repository, PasswordEncoder passwordEncoder) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public UserAccount register(String phone, String password, String confirmPassword) {
        String normalized = phone == null ? "" : phone.trim();
        if (!normalized.matches("\\d{6,20}")) throw new IllegalArgumentException("手机号应为 6–20 位数字");
        if (password == null || password.length() < 6) throw new IllegalArgumentException("密码至少 6 位");
        if (!password.equals(confirmPassword)) throw new IllegalArgumentException("两次输入的密码不一致");
        if (repository.existsByPhone(normalized)) throw new IllegalArgumentException("该手机号已注册");
        return repository.save(new UserAccount(normalized, passwordEncoder.encode(password)));
    }

    public UserDetails loadUserByUsername(String phone) {
        UserAccount account = repository.findByPhone(phone)
                .orElseThrow(() -> new UsernameNotFoundException("账号或密码错误"));
        return User.withUsername(account.getPhone()).password(account.getPasswordHash())
                .disabled(!account.isEnabled()).roles("USER").build();
    }

    public UserAccount findByPhone(String phone) {
        return repository.findByPhone(phone).orElseThrow(() -> new UsernameNotFoundException("用户不存在"));
    }
}
