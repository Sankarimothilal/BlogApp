package com.blogsphere.controller;

import com.blogsphere.entity.Post;
import com.blogsphere.entity.Role;
import com.blogsphere.entity.User;
import com.blogsphere.repository.PostRepository;
import com.blogsphere.repository.PostEngagementEventRepository;
import com.blogsphere.repository.UserRepository;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK, properties = {
        "spring.datasource.url=jdbc:h2:mem:postviews;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.sql.init.mode=never",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.security.oauth2.client.registration.google.client-id=test-client",
        "spring.security.oauth2.client.registration.google.client-secret=test-secret",
        "blogsphere.jwt.secret=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY="
})
@AutoConfigureMockMvc
class PostViewCountingIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PostRepository postRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PostEngagementEventRepository engagementEventRepository;

    private Long postId;
    private String firstReaderEmail;
    private String secondReaderEmail;

    @BeforeEach
    void setUp() {
        String suffix = UUID.randomUUID().toString();
        User author = userRepository.save(new User("Author", "author-" + suffix + "@example.test", "hash", Role.ROLE_AUTHOR));
        firstReaderEmail = "reader-one-" + suffix + "@example.test";
        secondReaderEmail = "reader-two-" + suffix + "@example.test";
        userRepository.save(new User("Reader One", firstReaderEmail, "hash", Role.ROLE_READER));
        userRepository.save(new User("Reader Two", secondReaderEmail, "hash", Role.ROLE_READER));

        Post post = new Post();
        post.setAuthor(author);
        post.setTitle("Accurate views");
        post.setSlug("accurate-views-" + suffix);
        post.setContentHtml("<p>Content</p>");
        post.setStatus("PUBLISHED");
        post.setViewCount(23L);
        postId = postRepository.saveAndFlush(post).getId();
    }

    @Test
    void anonymousViewerCookieDeduplicatesRequestsAndOtherVisitorsCountSeparately() throws Exception {
        MvcResult first = mockMvc.perform(get("/api/posts/{id}", postId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.viewCount").value(24))
                .andReturn();
        Cookie viewerCookie = first.getResponse().getCookie("blogsphere_viewer");
        assertNotNull(viewerCookie);
        assertTrueHttpOnly(first);

        mockMvc.perform(get("/api/posts/{id}", postId).cookie(viewerCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.viewCount").value(24));

        mockMvc.perform(get("/api/posts/{id}", postId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.viewCount").value(25));
        assertEquals(25L, postRepository.findById(postId).orElseThrow().getViewCount());
        assertEquals(2, engagementEventRepository.countByPost_IdAndEventType(postId, "VIEW"));
    }

    @Test
    void authenticatedUsersAreDeduplicatedIndependently() throws Exception {
        mockMvc.perform(get("/api/posts/{id}", postId).with(user(firstReaderEmail).roles("READER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.viewCount").value(24));
        mockMvc.perform(get("/api/posts/{id}", postId).with(user(firstReaderEmail).roles("READER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.viewCount").value(24));
        mockMvc.perform(get("/api/posts/{id}", postId).with(user(secondReaderEmail).roles("READER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.viewCount").value(25));
        assertEquals(2, engagementEventRepository.countByPost_IdAndEventType(postId, "VIEW"));
    }

    @Test
    void likeActionsRecordNewLikesWithoutErasingTheEngagementEventWhenUnliked() throws Exception {
        mockMvc.perform(post("/api/posts/{id}/like", postId).with(user(firstReaderEmail).roles("READER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.liked").value(true));
        mockMvc.perform(post("/api/posts/{id}/like", postId).with(user(firstReaderEmail).roles("READER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.liked").value(false));

        assertEquals(1, engagementEventRepository.countByPost_IdAndEventType(postId, "LIKE"));
    }

    private void assertTrueHttpOnly(MvcResult result) {
        String setCookie = result.getResponse().getHeader("Set-Cookie");
        org.junit.jupiter.api.Assertions.assertTrue(setCookie != null && setCookie.toLowerCase().contains("httponly"));
    }
}
