package com.blogsphere.controller;

import com.blogsphere.entity.Role;
import com.blogsphere.entity.User;
import com.blogsphere.repository.UserRepository;
import com.blogsphere.service.FileStorageService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK, properties = {
        "spring.datasource.url=jdbc:h2:mem:avatar-persistence;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE",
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
class ProfileAvatarPersistenceIntegrationTest {

    private static final Path UPLOAD_DIRECTORY = createUploadDirectory();

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private FileStorageService fileStorageService;
    @Autowired private ObjectMapper objectMapper;

    private User author;
    private String password;

    @DynamicPropertySource
    static void registerUploadDirectory(DynamicPropertyRegistry registry) {
        registry.add("blogsphere.upload.dir", () -> UPLOAD_DIRECTORY.toString());
    }

    @BeforeEach
    void createAuthor() {
        ReflectionTestUtils.setField(fileStorageService, "uploadDir", UPLOAD_DIRECTORY.toString());
        String suffix = UUID.randomUUID().toString();
        password = "avatar-password-" + suffix;
        author = userRepository.save(new User("Avatar Author", "avatar-" + suffix + "@example.test",
                passwordEncoder.encode(password), Role.ROLE_AUTHOR));
    }

    @Test
    void uploadedAvatarIsStoredAndReturnedAfterLogoutAndLoginAgain() throws Exception {
        byte[] pngHeader = {(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10};
        MockMultipartFile image = new MockMultipartFile("file", "profile.png", "image/png", pngHeader);

        String avatarUrl = mockMvc.perform(multipart("/api/users/profile/avatar").file(image)
                        .with(user(author.getEmail()).roles("AUTHOR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.avatarUrl").isString())
                .andReturn().getResponse().getContentAsString();
        String savedUrl = objectMapper.readTree(avatarUrl).path("data").path("avatarUrl").asText();

        User savedAuthor = userRepository.findById(author.getId()).orElseThrow();
        assertEquals(savedUrl, savedAuthor.getAvatarUrl());
        Path savedImage = UPLOAD_DIRECTORY.resolve(Path.of(savedUrl).getFileName());
        assertTrue(Files.isRegularFile(savedImage));

        String firstToken = loginAndAssertAvatar(savedUrl);
        mockMvc.perform(post("/api/auth/logout").header("Authorization", "Bearer " + firstToken))
                .andExpect(status().isOk());

        String secondToken = loginAndAssertAvatar(savedUrl);
        mockMvc.perform(get("/api/users/{id}/profile", author.getId())
                        .header("Authorization", "Bearer " + secondToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.avatarUrl").value(savedUrl));
    }

    private String loginAndAssertAvatar(String expectedAvatarUrl) throws Exception {
        String response = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginPayload(author.getEmail(), password))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.avatarUrl").value(expectedAvatarUrl))
                .andReturn().getResponse().getContentAsString();
        JsonNode body = objectMapper.readTree(response);
        return body.path("data").path("token").asText();
    }

    private static Path createUploadDirectory() {
        try {
            return Files.createTempDirectory("blogsphere-avatar-persistence-");
        } catch (Exception exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }

    private record LoginPayload(String email, String password) {}
}
