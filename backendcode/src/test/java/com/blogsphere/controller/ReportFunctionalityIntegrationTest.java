package com.blogsphere.controller;

import com.blogsphere.entity.Post;
import com.blogsphere.entity.Role;
import com.blogsphere.entity.User;
import com.blogsphere.repository.PostRepository;
import com.blogsphere.repository.ReportRepository;
import com.blogsphere.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK, properties = {
        "spring.datasource.url=jdbc:h2:mem:reports;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE",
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
class ReportFunctionalityIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private PostRepository postRepository;
    @Autowired private ReportRepository reportRepository;

    private User author;
    private User reader;
    private User otherReader;
    private User admin;
    private Post post;

    @BeforeEach
    void setUp() {
        // The other integration tests keep named in-memory H2 databases alive between contexts.
        reportRepository.deleteAll();
        String suffix = UUID.randomUUID().toString();
        author = userRepository.save(new User("Author", "author-" + suffix + "@example.test", "hash", Role.ROLE_AUTHOR));
        reader = userRepository.save(new User("Reader", "reader-" + suffix + "@example.test", "hash", Role.ROLE_READER));
        otherReader = userRepository.save(new User("Other", "other-" + suffix + "@example.test", "hash", Role.ROLE_READER));
        admin = userRepository.save(new User("Admin", "admin-" + suffix + "@example.test", "hash", Role.ROLE_ADMIN));
        post = new Post();
        post.setAuthor(author);
        post.setTitle("Reported article");
        post.setSlug("reported-" + suffix);
        post.setContentHtml("<p>Article</p>");
        post = postRepository.save(post);
    }

    @Test
    void authenticatedReaderCanSubmitEveryAllowedReasonAndSeePrivatePaginatedHistory() throws Exception {
        String[] reasons = {"Spam", "Misleading information", "Inappropriate content",
                "Harassment or abusive content", "Copyright violation", "Other"};
        for (String reason : reasons) {
            String body = "{\"reason\":\"" + reason + "\",\"description\":\"Please review this article.\"}";
            mockMvc.perform(post("/api/posts/{id}/report", post.getId())
                            .with(user(reader.getEmail()).roles("READER"))
                            .contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isOk());
        }

        mockMvc.perform(get("/api/users/me/reports?page=0&size=2").with(user(reader.getEmail()).roles("READER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(6))
                .andExpect(jsonPath("$.data.content.length()").value(2))
                .andExpect(jsonPath("$.data.content[0].blogTitle").value("Reported article"))
                .andExpect(jsonPath("$.data.content[0].description").value("Please review this article."))
                .andExpect(jsonPath("$.data.content[0].status").value("PENDING"));

        mockMvc.perform(get("/api/users/me/reports").with(user(otherReader.getEmail()).roles("READER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(0));
        assertEquals(6, reportRepository.count());
    }

    @Test
    void rejectsAnonymousInvalidAndRecentDuplicateReports() throws Exception {
        String valid = "{\"reason\":\"Spam\"}";
        mockMvc.perform(post("/api/posts/{id}/report", post.getId()).contentType(MediaType.APPLICATION_JSON).content(valid))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/posts/{id}/report", post.getId())
                        .with(user(reader.getEmail()).roles("READER"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/posts/{id}/report", post.getId())
                        .with(user(reader.getEmail()).roles("READER"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"not a reason\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/posts/{id}/report", post.getId())
                        .with(user(reader.getEmail()).roles("READER"))
                        .contentType(MediaType.APPLICATION_JSON).content(valid))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/posts/{id}/report", post.getId())
                        .with(user(reader.getEmail()).roles("READER"))
                        .contentType(MediaType.APPLICATION_JSON).content(valid))
                .andExpect(status().isConflict());
        assertEquals(1, reportRepository.count());
    }

    @Test
    void adminCanReviewSubmittedReportAndReaderSeesUpdatedStatus() throws Exception {
        mockMvc.perform(post("/api/posts/{id}/report", post.getId())
                        .with(user(reader.getEmail()).roles("READER"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"Other\",\"description\":\"Check details\"}"))
                .andExpect(status().isOk());
        Long reportId = reportRepository.findAll().get(0).getId();

        mockMvc.perform(get("/api/admin/dashboard").with(user(admin.getEmail()).roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.recentReports[0].description").value("Check details"));

        mockMvc.perform(put("/api/admin/reports/{id}", reportId)
                        .with(user(admin.getEmail()).roles("ADMIN")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"REVIEWED\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/users/me/reports").with(user(reader.getEmail()).roles("READER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].status").value("REVIEWED"));
    }
}
