package com.blogsphere.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.UserRequestPostProcessor;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Arrays;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK, properties = {
        "spring.datasource.url=jdbc:h2:mem:videoresource;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.sql.init.mode=never",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.security.oauth2.client.registration.google.client-id=test-client",
        "spring.security.oauth2.client.registration.google.client-secret=test-secret",
        "blogsphere.upload.dir=target/video-resource-integration-uploads"
})
@AutoConfigureMockMvc
class VideoResourceIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void uploadedMp4IsServedWithItsMimeTypeAndByteRanges() throws Exception {
        byte[] content = new byte[] { 0, 0, 0, 24, 'f', 't', 'y', 'p', 'i', 's', 'o', 'm' };
        uploadAndVerifyRange("clip-" + UUID.randomUUID() + ".mp4", "video/mp4", content);
    }

    @Test
    void uploadedWebmIsServedWithItsMimeTypeAndByteRanges() throws Exception {
        byte[] content = new byte[] { 0x1a, 0x45, (byte) 0xdf, (byte) 0xa3, 0, 0, 0, 0 };
        uploadAndVerifyRange("clip-" + UUID.randomUUID() + ".webm", "video/webm", content);
    }

    private void uploadAndVerifyRange(String name, String mediaType, byte[] bytes) throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", name, mediaType, bytes);
        String uploadResponse = mockMvc.perform(multipart("/api/media/video").file(file).with(asAuthor()))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.data.url").exists())
                        .andReturn().getResponse().getContentAsString();

        String url = objectMapper.readTree(uploadResponse).path("data").path("url").asText();
        assertTrue(url.matches("/uploads/[A-Za-z0-9_-]+\\.(?:mp4|webm)"));
        byte[] expectedRange = Arrays.copyOfRange(bytes, 2, 7);

        mockMvc.perform(get(url).header("Range", "bytes=2-6"))
                .andExpect(status().isPartialContent())
                .andExpect(content().contentTypeCompatibleWith(MediaType.parseMediaType(mediaType)))
                .andExpect(header().string("Content-Range", "bytes 2-6/" + bytes.length))
                .andExpect(content().bytes(expectedRange));
    }

    private UserRequestPostProcessor asAuthor() {
        return user("video-author").authorities(() -> "ROLE_AUTHOR");
    }
}
