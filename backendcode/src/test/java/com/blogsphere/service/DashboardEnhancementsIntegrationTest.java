package com.blogsphere.service;

import com.blogsphere.dto.response.ReaderDashboardDTO;
import com.blogsphere.dto.response.UserDashboardStatsDTO;
import com.blogsphere.entity.*;
import com.blogsphere.repository.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:dashboard-enhancements;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.sql.init.mode=never",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.security.oauth2.client.registration.google.client-id=test-client",
        "spring.security.oauth2.client.registration.google.client-secret=test-secret"
})
class DashboardEnhancementsIntegrationTest {

    @Autowired private DashboardService dashboardService;
    @Autowired private UserRepository userRepository;
    @Autowired private PostRepository postRepository;
    @Autowired private PostEngagementEventRepository eventRepository;
    @Autowired private ReadingHistoryRepository readingHistoryRepository;
    @Autowired private FollowRepository followRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    @Test
    void authorAnalyticsAggregateOnlyTheirPublishedPostsForSelectedRanges() {
        User author = createUser("analytics-author", Role.ROLE_AUTHOR);
        User otherAuthor = createUser("analytics-other", Role.ROLE_AUTHOR);
        LocalDateTime now = LocalDateTime.now();
        Post ownPost = createPost(author, "Own post", "PUBLISHED", 11L, now.minusDays(2));
        createPost(otherAuthor, "Private to another author", "PUBLISHED", 100L, now.minusDays(1));
        eventRepository.save(new PostEngagementEvent(ownPost, "VIEW", now.minusDays(2)));
        eventRepository.save(new PostEngagementEvent(ownPost, "VIEW", now.minusDays(2).plusHours(1)));
        eventRepository.save(new PostEngagementEvent(ownPost, "LIKE", now.minusDays(2).plusHours(2)));
        eventRepository.save(new PostEngagementEvent(ownPost, "COMMENT", now.minusDays(2).plusHours(3)));
        eventRepository.save(new PostEngagementEvent(ownPost, "VIEW", now.minusDays(45)));

        UserDashboardStatsDTO weekly = dashboardService.getUserDashboard(author, "7d");
        assertEquals(7, weekly.getEngagementSeries().size());
        assertEquals(2, weekly.getEngagementSeries().stream().mapToLong(UserDashboardStatsDTO.DailyEngagementDTO::getViews).sum());
        assertEquals(1, weekly.getEngagementSeries().stream().mapToLong(UserDashboardStatsDTO.DailyEngagementDTO::getLikes).sum());
        assertEquals(1, weekly.getEngagementSeries().stream().mapToLong(UserDashboardStatsDTO.DailyEngagementDTO::getComments).sum());
        assertEquals(1, weekly.getTopPerformingArticles().size());
        assertEquals(ownPost.getId(), weekly.getTopPerformingArticles().get(0).getId());

        UserDashboardStatsDTO monthly = dashboardService.getUserDashboard(author, "30d");
        assertEquals(30, monthly.getEngagementSeries().size());
        assertEquals(2, monthly.getTopPerformingArticles().get(0).getViews());

        UserDashboardStatsDTO allTime = dashboardService.getUserDashboard(author, "all");
        assertEquals(1, allTime.getTopPerformingArticles().size());
        assertEquals(11, allTime.getTopPerformingArticles().get(0).getViews());
        assertEquals(3, allTime.getEngagementSeries().stream().mapToLong(UserDashboardStatsDTO.DailyEngagementDTO::getViews).sum());
        assertThrows(org.springframework.web.server.ResponseStatusException.class,
                () -> dashboardService.getUserDashboard(author, "90d"));
    }

    @Test
    void readerDashboardReturnsOwnRecentReadsAndPublishedPersonalizedRecommendations() {
        User reader = createUser("dashboard-reader", Role.ROLE_READER);
        User followedAuthor = createUser("followed-author", Role.ROLE_AUTHOR);
        LocalDateTime now = LocalDateTime.now();
        Post readPost = createPost(followedAuthor, "Already read", "PUBLISHED", 0L, now.minusDays(3));
        Post recommendedPost = createPost(followedAuthor, "Fresh from followed author", "PUBLISHED", 0L, now.minusDays(1));
        Post draft = createPost(followedAuthor, "Never recommend a draft", "DRAFT", 0L, now);
        readingHistoryRepository.save(new ReadingHistory(reader, readPost));
        followRepository.save(new Follow(reader, followedAuthor));

        ReaderDashboardDTO dashboard = dashboardService.getReaderDashboard(reader);
        assertEquals(1, dashboard.getRecentlyReadArticles().size());
        assertEquals(readPost.getId(), dashboard.getRecentlyReadArticles().get(0).article().getId());
        assertTrue(dashboard.getRecentlyReadArticles().get(0).viewedAt() != null);
        assertTrue(dashboard.getRecommendedArticles().stream().anyMatch(post -> post.getId().equals(recommendedPost.getId())));
        assertFalse(dashboard.getRecommendedArticles().stream().anyMatch(post -> post.getId().equals(readPost.getId())));
        assertFalse(dashboard.getRecommendedArticles().stream().anyMatch(post -> post.getId().equals(draft.getId())));
    }

    private User createUser(String prefix, Role role) {
        String token = UUID.randomUUID().toString();
        return userRepository.save(new User(prefix, prefix + "-" + token + "@example.test",
                passwordEncoder.encode("test-password"), role));
    }

    private Post createPost(User author, String title, String status, Long views, LocalDateTime createdAt) {
        String token = UUID.randomUUID().toString();
        Post post = new Post();
        post.setAuthor(author);
        post.setTitle(title);
        post.setSlug(title.toLowerCase().replace(' ', '-') + "-" + token);
        post.setContentHtml("<p>Dashboard integration content</p>");
        post.setStatus(status);
        post.setViewCount(views);
        post.setCreatedAt(createdAt);
        return postRepository.save(post);
    }
}
