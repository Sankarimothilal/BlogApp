package com.blogsphere.dto.response;

import java.time.LocalDateTime;

public class ReportHistoryDTO {

    private Long id;
    private Long postId;
    private String blogTitle;
    private String reason;
    private String description;
    private String status;
    private LocalDateTime createdAt;

    public ReportHistoryDTO() {}

    public ReportHistoryDTO(Long id, Long postId, String blogTitle, String reason,
                            String description, String status, LocalDateTime createdAt) {
        this.id = id;
        this.postId = postId;
        this.blogTitle = blogTitle;
        this.reason = reason;
        this.description = description;
        this.status = status;
        this.createdAt = createdAt;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getPostId() { return postId; }
    public void setPostId(Long postId) { this.postId = postId; }
    public String getBlogTitle() { return blogTitle; }
    public void setBlogTitle(String blogTitle) { this.blogTitle = blogTitle; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
