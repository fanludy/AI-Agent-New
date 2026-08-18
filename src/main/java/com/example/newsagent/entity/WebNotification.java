package com.example.newsagent.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "web_notifications", indexes = @Index(name = "idx_notification_user_time", columnList = "userId,createdAt"))
public class WebNotification {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false)
    private Long userId;
    @Column(nullable = false)
    private String title;
    @Column(nullable = false, length = 2000)
    private String content;
    @Column(nullable = false, length = 1000)
    private String url;
    @Column(nullable = false)
    private boolean readFlag;
    @Column(nullable = false)
    private LocalDateTime createdAt;

    protected WebNotification() { }

    public WebNotification(Long userId, String title, String content, String url) {
        this.userId = userId;
        this.title = title;
        this.content = content;
        this.url = url;
        this.readFlag = false;
        this.createdAt = LocalDateTime.now();
    }

    public void markRead() { this.readFlag = true; }
    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public String getTitle() { return title; }
    public String getContent() { return content; }
    public String getUrl() { return url; }
    public boolean isReadFlag() { return readFlag; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
