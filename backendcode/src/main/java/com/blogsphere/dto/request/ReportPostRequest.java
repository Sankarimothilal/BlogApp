package com.blogsphere.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class ReportPostRequest {

    @NotBlank(message = "Reason is required")
    @Size(max = 80, message = "Reason must be 80 characters or fewer")
    private String reason;

    @Size(max = 1000, message = "Description must be 1000 characters or fewer")
    private String description;

    public ReportPostRequest() {}

    public ReportPostRequest(String reason) {
        this.reason = reason;
    }

    public ReportPostRequest(String reason, String description) {
        this.reason = reason;
        this.description = description;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }
}
