package com.blogsphere.dto.response;

import java.util.List;
import java.util.Map;

public class UserDashboardStatsDTO {

    private long publishedBlogs;
    private long drafts;
    private long totalViews;
    private long totalLikes;
    private long totalComments;
    private long totalBookmarks;
    private double engagementRate;
    private long avgViewsPerArticle;
    private String topPerformingBlogTitle;
    private long topPerformingBlogViews;
    private Map<String, Long> weeklyActivity;
    private List<ActivityItemDTO> recentActivity;
    private List<DailyEngagementDTO> engagementSeries;
    private List<TopPerformingArticleDTO> topPerformingArticles;

    public UserDashboardStatsDTO() {}

    public UserDashboardStatsDTO(long publishedBlogs, long drafts, long totalViews, long totalLikes, List<ActivityItemDTO> recentActivity) {
        this.publishedBlogs = publishedBlogs;
        this.drafts = drafts;
        this.totalViews = totalViews;
        this.totalLikes = totalLikes;
        this.recentActivity = recentActivity;
    }

    public long getPublishedBlogs() {
        return publishedBlogs;
    }

    public void setPublishedBlogs(long publishedBlogs) {
        this.publishedBlogs = publishedBlogs;
    }

    public long getDrafts() {
        return drafts;
    }

    public void setDrafts(long drafts) {
        this.drafts = drafts;
    }

    public long getTotalViews() {
        return totalViews;
    }

    public void setTotalViews(long totalViews) {
        this.totalViews = totalViews;
    }

    public long getTotalLikes() {
        return totalLikes;
    }

    public void setTotalLikes(long totalLikes) {
        this.totalLikes = totalLikes;
    }

    public long getTotalComments() {
        return totalComments;
    }

    public void setTotalComments(long totalComments) {
        this.totalComments = totalComments;
    }

    public long getTotalBookmarks() {
        return totalBookmarks;
    }

    public void setTotalBookmarks(long totalBookmarks) {
        this.totalBookmarks = totalBookmarks;
    }

    public double getEngagementRate() {
        return engagementRate;
    }

    public void setEngagementRate(double engagementRate) {
        this.engagementRate = engagementRate;
    }

    public long getAvgViewsPerArticle() {
        return avgViewsPerArticle;
    }

    public void setAvgViewsPerArticle(long avgViewsPerArticle) {
        this.avgViewsPerArticle = avgViewsPerArticle;
    }

    public String getTopPerformingBlogTitle() {
        return topPerformingBlogTitle;
    }

    public void setTopPerformingBlogTitle(String topPerformingBlogTitle) {
        this.topPerformingBlogTitle = topPerformingBlogTitle;
    }

    public long getTopPerformingBlogViews() {
        return topPerformingBlogViews;
    }

    public void setTopPerformingBlogViews(long topPerformingBlogViews) {
        this.topPerformingBlogViews = topPerformingBlogViews;
    }

    public Map<String, Long> getWeeklyActivity() {
        return weeklyActivity;
    }

    public void setWeeklyActivity(Map<String, Long> weeklyActivity) {
        this.weeklyActivity = weeklyActivity;
    }

    public List<ActivityItemDTO> getRecentActivity() {
        return recentActivity;
    }

    public void setRecentActivity(List<ActivityItemDTO> recentActivity) {
        this.recentActivity = recentActivity;
    }

    public List<DailyEngagementDTO> getEngagementSeries() { return engagementSeries; }
    public void setEngagementSeries(List<DailyEngagementDTO> engagementSeries) { this.engagementSeries = engagementSeries; }
    public List<TopPerformingArticleDTO> getTopPerformingArticles() { return topPerformingArticles; }
    public void setTopPerformingArticles(List<TopPerformingArticleDTO> topPerformingArticles) { this.topPerformingArticles = topPerformingArticles; }

    public static class DailyEngagementDTO {
        private String label;
        private long views;
        private long likes;
        private long comments;

        public DailyEngagementDTO() {}
        public DailyEngagementDTO(String label, long views, long likes, long comments) {
            this.label = label;
            this.views = views;
            this.likes = likes;
            this.comments = comments;
        }
        public String getLabel() { return label; }
        public void setLabel(String label) { this.label = label; }
        public long getViews() { return views; }
        public void setViews(long views) { this.views = views; }
        public long getLikes() { return likes; }
        public void setLikes(long likes) { this.likes = likes; }
        public long getComments() { return comments; }
        public void setComments(long comments) { this.comments = comments; }
    }

    public static class TopPerformingArticleDTO {
        private Long id;
        private String title;
        private long views;
        private long likes;
        private long comments;

        public TopPerformingArticleDTO() {}
        public TopPerformingArticleDTO(Long id, String title, long views, long likes, long comments) {
            this.id = id;
            this.title = title;
            this.views = views;
            this.likes = likes;
            this.comments = comments;
        }
        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public String getTitle() { return title; }
        public void setTitle(String title) { this.title = title; }
        public long getViews() { return views; }
        public void setViews(long views) { this.views = views; }
        public long getLikes() { return likes; }
        public void setLikes(long likes) { this.likes = likes; }
        public long getComments() { return comments; }
        public void setComments(long comments) { this.comments = comments; }
    }

    public static class ActivityItemDTO {
        private String type; // LIKE, COMMENT, PUBLISH
        private String text;
        private String timestamp;

        public ActivityItemDTO() {}

        public ActivityItemDTO(String type, String text, String timestamp) {
            this.type = type;
            this.text = text;
            this.timestamp = timestamp;
        }

        public String getType() {
            return type;
        }

        public void setType(String type) {
            this.type = type;
        }

        public String getText() {
            return text;
        }

        public void setText(String text) {
            this.text = text;
        }

        public String getTimestamp() {
            return timestamp;
        }

        public void setTimestamp(String timestamp) {
            this.timestamp = timestamp;
        }
    }
}
