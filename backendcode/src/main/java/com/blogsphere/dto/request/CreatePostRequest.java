package com.blogsphere.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import java.util.List;

public class CreatePostRequest {

    private String title;

    private String category; // category name or id

    private List<String> tags; // e.g. ["java", "springboot", "web"]

    private String content;

    private String summary;

    private String coverImage;

    private Boolean allowComments;

    @NotBlank(message = "Status is required")
    @Pattern(regexp = "(?i)^(DRAFT|PUBLISHED)$", message = "Status must be DRAFT or PUBLISHED")
    private String status;

    public CreatePostRequest() {}

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public List<String> getTags() {
        return tags;
    }

    public void setTags(List<String> tags) {
        this.tags = tags;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getSummary() {
        return summary;
    }

    public void setSummary(String summary) {
        this.summary = summary;
    }

    public String getCoverImage() {
        return coverImage;
    }

    public void setCoverImage(String coverImage) {
        this.coverImage = coverImage;
    }

    public Boolean getAllowComments() { return allowComments; }

    public void setAllowComments(Boolean allowComments) { this.allowComments = allowComments; }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
}
