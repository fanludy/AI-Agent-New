package com.example.newsagent.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "preferences", uniqueConstraints = @UniqueConstraint(name = "uk_preference_user_keyword", columnNames = {"userId", "keyword"}))
public class Preference {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false)
    private Long userId;
    @Column(nullable = false)
    private String keyword;
    @Column(nullable = false)
    private String broadCategory;
    @Column(nullable = false)
    private boolean blocked;
    @Column(nullable = false)
    private LocalDateTime lastUpdated;

    protected Preference() { }

    public Preference(Long userId, String keyword, String broadCategory, boolean blocked) {
        this.userId = userId;
        this.keyword = keyword;
        this.broadCategory = broadCategory;
        this.blocked = blocked;
        this.lastUpdated = LocalDateTime.now();
    }

    public void update(String broadCategory, boolean blocked) {
        this.broadCategory = broadCategory;
        this.blocked = blocked;
        this.lastUpdated = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public String getKeyword() { return keyword; }
    public String getBroadCategory() { return broadCategory; }
    public boolean isBlocked() { return blocked; }
    public LocalDateTime getLastUpdated() { return lastUpdated; }
}
