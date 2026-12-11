package com.blogsphere.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "post_engagement_events", indexes = {
        @Index(name = "idx_engagement_post_created", columnList = "post_id, created_at"),
        @Index(name = "idx_engagement_created_type", columnList = "created_at, event_type")
})
public class PostEngagementEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "post_id", nullable = false)
    private Post post;

    @Column(name = "event_type", nullable = false, length = 20)
    private String eventType;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    protected PostEngagementEvent() {}

    public PostEngagementEvent(Post post, String eventType, LocalDateTime createdAt) {
        this.post = post;
        this.eventType = eventType;
        this.createdAt = createdAt == null ? LocalDateTime.now() : createdAt;
    }

    public Long getId() { return id; }
    public Post getPost() { return post; }
    public String getEventType() { return eventType; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
