package com.blogsphere.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class CreateAuthorRequest {
    @NotBlank(message = "Please tell us why you want to become an author")
    @Size(max = 500, message = "The reason must be 500 characters or fewer")
    private String reason;

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
