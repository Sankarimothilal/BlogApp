package com.blogsphere.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "post_view_dedup", uniqueConstraints = {
        @UniqueConstraint(name = "uq_post_viewer", columnNames = {"post_id", "viewer_key"})
}, indexes = {
        @Index(name = "idx_post_view_dedup_viewed_at", columnList = "viewed_at")
})
public class PostViewDedup {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "post_id", nullable = false)
    private Post post;

    @Column(name = "viewer_key", nullable = false, length = 64)
    private String viewerKey;

    @Column(name = "viewed_at", nullable = false)
    private LocalDateTime viewedAt;

    protected PostViewDedup() {}

    public PostViewDedup(Post post, String viewerKey, LocalDateTime viewedAt) {
        this.post = post;
        this.viewerKey = viewerKey;
        this.viewedAt = viewedAt;
    }

    public LocalDateTime getViewedAt() {
        return viewedAt;
    }

    public void setViewedAt(LocalDateTime viewedAt) {
        this.viewedAt = viewedAt;
    }
}
