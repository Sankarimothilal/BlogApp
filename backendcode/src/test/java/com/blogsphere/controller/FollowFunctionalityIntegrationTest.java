package com.blogsphere.controller;

import com.blogsphere.entity.Role;
import com.blogsphere.entity.User;
import com.blogsphere.repository.FollowRepository;
import com.blogsphere.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK, properties = {
        "spring.datasource.url=jdbc:h2:mem:follows;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE",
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
class FollowFunctionalityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private FollowRepository followRepository;

    private User author;
    private User reader;

    @BeforeEach
    void setUp() {
        String suffix = UUID.randomUUID().toString();
        author = userRepository.save(new User("Author", "author-" + suffix + "@example.test", "hash", Role.ROLE_AUTHOR));
        reader = userRepository.save(new User("Reader", "reader-" + suffix + "@example.test", "hash", Role.ROLE_READER));
    }

    @Test
    void followStateAndFollowerCountPersistAcrossProfileAndToggleRequests() throws Exception {
        mockMvc.perform(get("/api/users/{id}/profile", author.getId()).with(user(reader.getEmail()).roles("READER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.followedByCurrentUser").value(false))
                .andExpect(jsonPath("$.data.followersCount").value(0));

        mockMvc.perform(post("/api/users/{id}/follow", author.getId()).with(user(reader.getEmail()).roles("READER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.following").value(true))
                .andExpect(jsonPath("$.data.followersCount").value(1));

        assertEquals(1, followRepository.countByFollowing(author));
        mockMvc.perform(get("/api/users/{id}/profile", author.getId()).with(user(reader.getEmail()).roles("READER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.followedByCurrentUser").value(true))
                .andExpect(jsonPath("$.data.followersCount").value(1));

        mockMvc.perform(post("/api/users/{id}/follow", author.getId()).with(user(reader.getEmail()).roles("READER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.following").value(false))
                .andExpect(jsonPath("$.data.followersCount").value(0));
        assertEquals(0, followRepository.countByFollowing(author));
    }

    @Test
    void anonymousCanReadProfileButCannotFollowAndUsersCannotFollowThemselves() throws Exception {
        mockMvc.perform(get("/api/users/{id}/profile", author.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.followedByCurrentUser").value(false))
                .andExpect(jsonPath("$.data.followersCount").value(0));

        mockMvc.perform(post("/api/users/{id}/follow", author.getId()))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/users/{id}/follow", reader.getId()).with(user(reader.getEmail()).roles("READER")))
                .andExpect(status().isBadRequest());
    }
}
