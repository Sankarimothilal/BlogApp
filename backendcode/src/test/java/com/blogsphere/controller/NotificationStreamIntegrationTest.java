package com.blogsphere.controller;

import com.blogsphere.entity.Role;
import com.blogsphere.entity.Notification;
import com.blogsphere.entity.User;
import com.blogsphere.repository.NotificationRepository;
import com.blogsphere.repository.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK, properties = {
        "spring.datasource.url=jdbc:h2:mem:notification-stream;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE",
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
class NotificationStreamIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private ObjectMapper objectMapper;

    private User user;
    private String password;

    @BeforeEach
    void createUser() {
        String suffix = UUID.randomUUID().toString();
        password = "stream-password-" + suffix;
        user = userRepository.save(new User("Stream User", "stream-" + suffix + "@example.test",
                passwordEncoder.encode(password), Role.ROLE_READER));
    }

    @Test
    void requiresJwtAndStartsAnAuthenticatedStreamThatClosesOnLogout() throws Exception {
        mockMvc.perform(get("/api/users/notifications/stream"))
                .andExpect(status().isUnauthorized());

        String response = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginPayload(user.getEmail(), password))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String token = objectMapper.readTree(response).path("data").path("token").asText();
        assertFalse(token.isBlank());

        mockMvc.perform(get("/api/users/notifications/stream")
                        .header("Authorization", "Bearer " + token)
                        .accept(MediaType.TEXT_EVENT_STREAM))
                .andExpect(request().asyncStarted());

        mockMvc.perform(post("/api/auth/logout").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    void marksOnlyTheAuthenticatedUsersNotificationAsReadAndPersistsTheChange() throws Exception {
        User otherUser = userRepository.save(new User("Other User", "other-" + UUID.randomUUID() + "@example.test",
                passwordEncoder.encode("other-password"), Role.ROLE_READER));
        Notification ownNotification = notificationRepository.saveAndFlush(new Notification(
                user, null, "LIKE", "Someone liked your blog.", "/blog-detail.html?id=1"));
        Notification otherNotification = notificationRepository.saveAndFlush(new Notification(
                otherUser, null, "LIKE", "Someone liked your blog.", "/blog-detail.html?id=2"));
        Notification ownUnreadNotification = notificationRepository.saveAndFlush(new Notification(
                user, null, "COMMENT", "Someone commented on your blog.", "/blog-detail.html?id=3"));

        mockMvc.perform(put("/api/users/notifications/{id}/read", otherNotification.getId())
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors
                                .user(user.getEmail()).authorities(() -> "ROLE_READER")))
                .andExpect(status().isOk());
        assertFalse(notificationRepository.findById(otherNotification.getId()).orElseThrow().isRead());

        mockMvc.perform(put("/api/users/notifications/{id}/read", ownNotification.getId())
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors
                                .user(user.getEmail()).authorities(() -> "ROLE_READER")))
                .andExpect(status().isOk());
        assertTrue(notificationRepository.findById(ownNotification.getId()).orElseThrow().isRead());

        mockMvc.perform(put("/api/users/notifications/read-all")
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors
                                .user(user.getEmail()).authorities(() -> "ROLE_READER")))
                .andExpect(status().isOk());
        assertTrue(notificationRepository.findById(ownUnreadNotification.getId()).orElseThrow().isRead());
        assertFalse(notificationRepository.findById(otherNotification.getId()).orElseThrow().isRead());
    }

    private record LoginPayload(String email, String password) {}
}
