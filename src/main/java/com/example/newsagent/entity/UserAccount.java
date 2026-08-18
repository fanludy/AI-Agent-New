package com.example.newsagent.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "user_accounts", uniqueConstraints = @UniqueConstraint(name = "uk_user_phone", columnNames = "phone"))
public class UserAccount {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, length = 32)
    private String phone;
    @Column(nullable = false, length = 100)
    private String passwordHash;
    @Column(nullable = false)
    private LocalDateTime registerTime;
    @Column(nullable = false)
    private boolean enabled = true;

    protected UserAccount() { }

    public UserAccount(String phone, String passwordHash) {
        this.phone = phone;
        this.passwordHash = passwordHash;
        this.registerTime = LocalDateTime.now();
        this.enabled = true;
    }

    public Long getId() { return id; }
    public String getPhone() { return phone; }
    public String getPasswordHash() { return passwordHash; }
    public LocalDateTime getRegisterTime() { return registerTime; }
    public boolean isEnabled() { return enabled; }
}
