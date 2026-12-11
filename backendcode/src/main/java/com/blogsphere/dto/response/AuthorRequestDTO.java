package com.blogsphere.dto.response;

import com.blogsphere.entity.AuthorRequest;
import java.time.LocalDateTime;

public class AuthorRequestDTO {
    private Long id;
    private Long userId;
    private String fullName;
    private String email;
    private String reason;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime reviewedAt;

    public static AuthorRequestDTO from(AuthorRequest request) {
        AuthorRequestDTO dto = new AuthorRequestDTO();
        dto.id = request.getId();
        dto.userId = request.getUser().getId();
        dto.fullName = request.getUser().getFullName();
        dto.email = request.getUser().getEmail();
        dto.reason = request.getReason();
        dto.status = request.getStatus().name();
        dto.createdAt = request.getCreatedAt();
        dto.reviewedAt = request.getReviewedAt();
        return dto;
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public String getFullName() { return fullName; }
    public String getEmail() { return email; }
    public String getReason() { return reason; }
    public String getStatus() { return status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getReviewedAt() { return reviewedAt; }
}
