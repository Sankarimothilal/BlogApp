package com.blogsphere.controller;

import com.blogsphere.entity.Post;
import com.blogsphere.entity.Comment;
import com.blogsphere.entity.User;
import com.blogsphere.entity.Follow;
import com.blogsphere.entity.Notification;
import com.blogsphere.repository.CommentRepository;
import com.blogsphere.repository.FollowRepository;
import com.blogsphere.repository.NotificationRepository;
import com.blogsphere.repository.PostEngagementEventRepository;
import com.blogsphere.repository.PostRepository;
import com.blogsphere.repository.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.UserRequestPostProcessor;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK, properties = {
        "spring.datasource.url=jdbc:h2:mem:poststatus;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.sql.init.mode=never",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.security.oauth2.client.registration.google.client-id=test-client",
        "spring.security.oauth2.client.registration.google.client-secret=test-secret"
})
@AutoConfigureMockMvc
class PostStatusValidationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PostRepository postRepository;

    @Autowired
    private CommentRepository commentRepository;

    @Autowired
    private FollowRepository followRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private PostEngagementEventRepository engagementEventRepository;

    @Autowired
    private ObjectMapper objectMapper;

    private User owner;

    @BeforeEach
    void setUp() {
        owner = userRepository.findByEmail("rohan@blogsphere.com").orElseThrow();
    }

    @Test
    void createsDraftAndPublishedPosts() throws Exception {
        long draftsBefore = postRepository.countByAuthorAndStatus(owner, "DRAFT");
        long publishedBefore = postRepository.countByAuthorAndStatus(owner, "PUBLISHED");

        mockMvc.perform(post("/api/posts")
                        .with(asOwner())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(postPayload("DRAFT")))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/posts")
                        .with(asOwner())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(postPayload("PUBLISHED")))
                .andExpect(status().isOk());

        assertEquals(draftsBefore + 1, postRepository.countByAuthorAndStatus(owner, "DRAFT"));
        assertEquals(publishedBefore + 1, postRepository.countByAuthorAndStatus(owner, "PUBLISHED"));
    }

    @Test
    void notifiesEachFollowerOnlyWhenDraftFirstBecomesPublished() throws Exception {
        User followerOne = createReader("follower-one");
        User followerTwo = createReader("follower-two");
        User nonFollower = createReader("non-follower");
        followRepository.save(new Follow(followerOne, owner));
        followRepository.save(new Follow(followerTwo, owner));

        String createResponse = mockMvc.perform(post("/api/posts").with(asOwner())
                        .contentType(MediaType.APPLICATION_JSON).content(postPayload("DRAFT")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        long postId = objectMapper.readTree(createResponse).path("data").path("id").asLong();
        assertEquals(0, notificationRepository.countByRecipientAndIsReadFalse(followerOne));

        mockMvc.perform(put("/api/posts/{id}", postId).with(asOwner())
                        .contentType(MediaType.APPLICATION_JSON).content(updatePayload("PUBLISHED")))
                .andExpect(status().isOk());

        assertEquals(1, notificationRepository.countByRecipientAndIsReadFalse(followerOne));
        assertEquals(1, notificationRepository.countByRecipientAndIsReadFalse(followerTwo));
        assertEquals(0, notificationRepository.countByRecipientAndIsReadFalse(nonFollower));
        Notification notification = notificationRepository.findByRecipientOrderByCreatedAtDesc(followerOne).get(0);
        assertEquals("AUTHOR_NEW_POST", notification.getType());
        assertTrue(notification.getMessage().contains("blog #" + postId));
        assertEquals("/blog-detail.html?id=" + postId, notification.getTargetUrl());

        mockMvc.perform(put("/api/posts/{id}", postId).with(asOwner())
                        .contentType(MediaType.APPLICATION_JSON).content(updatePayload("PUBLISHED")))
                .andExpect(status().isOk());
        assertEquals(1, notificationRepository.countByRecipientAndIsReadFalse(followerOne));
        assertEquals(1, notificationRepository.countByRecipientAndIsReadFalse(followerTwo));
    }

    @Test
    void notifiesACommentAuthorWhenTheirCommentReceivesAReply() throws Exception {
        Post post = createPublishedPost();
        User commenter = createReader("commenter");
        User replier = createReader("replier");
        String commentResponse = mockMvc.perform(post("/api/posts/{postId}/comments", post.getId())
                        .with(user(commenter.getEmail()).authorities(() -> "ROLE_READER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CommentRequest("Question", null))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        long commentId = objectMapper.readTree(commentResponse).path("data").path("id").asLong();

        mockMvc.perform(post("/api/posts/{postId}/comments", post.getId())
                        .with(user(replier.getEmail()).authorities(() -> "ROLE_READER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CommentRequest("Answer", commentId))))
                .andExpect(status().isOk());

        Notification replyNotification = notificationRepository.findByRecipientOrderByCreatedAtDesc(commenter).stream()
                .filter(notification -> "REPLY".equals(notification.getType()))
                .findFirst().orElseThrow();
        assertTrue(replyNotification.getMessage().contains("replied to your comment"));
        assertEquals("/blog-detail.html?id=" + post.getId(), replyNotification.getTargetUrl());
        assertEquals(2, engagementEventRepository.countByPost_IdAndEventType(post.getId(), "COMMENT"));
    }

    private User createReader(String prefix) {
        String suffix = UUID.randomUUID().toString();
        return userRepository.save(new User(prefix, prefix + "-" + suffix + "@example.test", "password", com.blogsphere.entity.Role.ROLE_READER));
    }

    @Test
    void ownerCanUpdatePostToDraft() throws Exception {
        Post post = createPublishedPost();

        mockMvc.perform(put("/api/posts/{id}", post.getId())
                        .with(asOwner())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updatePayload("DRAFT")))
                .andExpect(status().isOk());

        assertEquals("DRAFT", postRepository.findById(post.getId()).orElseThrow().getStatus());
    }

    @Test
    void rejectsUnknownStatusOnCreateAndUpdateWithoutChangingStoredStatus() throws Exception {
        long originalPostCount = postRepository.count();
        mockMvc.perform(post("/api/posts")
                        .with(asOwner())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(postPayload("ARCHIVED")))
                .andExpect(status().isBadRequest());
        assertEquals(originalPostCount, postRepository.count());

        Post post = createPublishedPost();
        mockMvc.perform(put("/api/posts/{id}", post.getId())
                        .with(asOwner())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updatePayload("ARCHIVED")))
                .andExpect(status().isBadRequest());
        assertEquals("PUBLISHED", postRepository.findById(post.getId()).orElseThrow().getStatus());
    }

    @Test
    void rejectsNullEmptyAndMissingStatusOnCreate() throws Exception {
        mockMvc.perform(post("/api/posts").with(asOwner())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(postPayload(null)))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/posts").with(asOwner())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(postPayload("")))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/posts").with(asOwner())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new PostRequest("No status", "<p>Body</p>"))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsNullAndEmptyStatusOnUpdate() throws Exception {
        Post post = createPublishedPost();

        mockMvc.perform(put("/api/posts/{id}", post.getId()).with(asOwner())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updatePayload(null)))
                .andExpect(status().isBadRequest());

        mockMvc.perform(put("/api/posts/{id}", post.getId()).with(asOwner())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updatePayload("")))
                .andExpect(status().isBadRequest());

        assertEquals("PUBLISHED", postRepository.findById(post.getId()).orElseThrow().getStatus());
    }

    @Test
    void commentSettingIsSavedOnPublishedAndDraftPostsAndSurvivesPublishing() throws Exception {
        Post publishedWithComments = createThroughApi("PUBLISHED", true);
        Post publishedWithoutComments = createThroughApi("PUBLISHED", false);
        Post draftWithComments = createThroughApi("DRAFT", true);
        Post draftWithoutComments = createThroughApi("DRAFT", false);

        assertEquals(true, publishedWithComments.isAllowComments());
        assertEquals(false, publishedWithoutComments.isAllowComments());
        assertEquals(true, draftWithComments.isAllowComments());
        assertEquals(false, draftWithoutComments.isAllowComments());

        mockMvc.perform(put("/api/posts/{id}", draftWithComments.getId()).with(asOwner())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(settingsPayload("PUBLISHED", true)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.allowComments").value(true));
        mockMvc.perform(put("/api/posts/{id}", draftWithoutComments.getId()).with(asOwner())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(settingsPayload("PUBLISHED", false)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.allowComments").value(false));

        assertEquals("PUBLISHED", postRepository.findById(draftWithoutComments.getId()).orElseThrow().getStatus());
        assertEquals(false, postRepository.findById(draftWithoutComments.getId()).orElseThrow().isAllowComments());
    }

    @Test
    void editingPublishedPostCanDisableAndReenableCommentsWithoutDeletingComments() throws Exception {
        Post post = createPublishedPost();
        Comment existing = commentRepository.saveAndFlush(new Comment(post, owner, null, "Existing comment"));

        mockMvc.perform(put("/api/posts/{id}", post.getId()).with(asOwner())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(settingsPayload("PUBLISHED", false)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.allowComments").value(false));
        assertEquals(1, commentRepository.countByPost(post));

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .get("/api/posts/{postId}/comments", post.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(0));

        mockMvc.perform(put("/api/posts/{id}", post.getId()).with(asOwner())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(settingsPayload("PUBLISHED", true)))
                .andExpect(status().isOk());
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .get("/api/posts/{postId}/comments", post.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1));

        mockMvc.perform(post("/api/posts/{postId}/comments", post.getId()).with(asOwner())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CommentRequest("A reply", existing.getId()))))
                .andExpect(status().isOk());
        assertEquals(2, commentRepository.countByPost(post));
    }

    @Test
    void directCommentAndReplyApiRejectsSubmissionsWhenCommentsAreDisabled() throws Exception {
        Post post = createPublishedPost();
        Comment existing = commentRepository.saveAndFlush(new Comment(post, owner, null, "Saved comment"));
        post.setAllowComments(false);
        postRepository.saveAndFlush(post);

        mockMvc.perform(post("/api/posts/{postId}/comments", post.getId()).with(asOwner())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CommentRequest("Blocked comment", null))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Comments are disabled for this blog"));

        mockMvc.perform(post("/api/posts/{postId}/comments", post.getId()).with(asOwner())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CommentRequest("Blocked reply", existing.getId()))))
                .andExpect(status().isConflict());

        assertEquals(1, commentRepository.countByPost(post));
    }

    @Test
    void uploadedVideoSourceSurvivesDraftSavePublishingAndPublicDetailRetrieval() throws Exception {
        String content = "<p>Before video</p><video class=\"blog-video\" src=\"/uploads/clip-123.mp4\" controls playsinline preload=\"metadata\"></video><p>After video</p>";
        String draftResponse = mockMvc.perform(post("/api/posts").with(asOwner())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(videoPayload("DRAFT", content)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long postId = objectMapper.readTree(draftResponse).path("data").path("id").asLong();

        Post savedDraft = postRepository.findById(postId).orElseThrow();
        assertTrue(savedDraft.getContentHtml().contains("src=\"/uploads/clip-123.mp4\""));
        assertTrue(savedDraft.getContentHtml().contains("controls"));

        mockMvc.perform(put("/api/posts/{id}", postId).with(asOwner())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(videoPayload("PUBLISHED", content)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.contentHtml").value(org.hamcrest.Matchers.containsString("src=\"/uploads/clip-123.mp4\"")));

        mockMvc.perform(get("/api/posts/{id}", postId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.contentHtml").value(org.hamcrest.Matchers.containsString("src=\"/uploads/clip-123.mp4\"")))
                .andExpect(jsonPath("$.data.contentHtml").value(org.hamcrest.Matchers.containsString("controls")));
    }

    @Test
    void externalVideoAndYoutubeEmbedSurviveDraftAndPublishedDetailResponses() throws Exception {
        String content = "<video class=\"blog-video\" src=\"https://cdn.example.test/media/clip.mp4?token=abc\" controls playsinline></video>"
                + "<iframe src=\"https://www.youtube-nocookie.com/embed/dQw4w9WgXcQ\" title=\"YouTube video\" "
                + "class=\"blog-video-embed\" allow=\"accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture; web-share\" "
                + "allowfullscreen referrerpolicy=\"strict-origin-when-cross-origin\"></iframe>";
        String draftResponse = mockMvc.perform(post("/api/posts").with(asOwner())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(videoPayload("DRAFT", content)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long postId = objectMapper.readTree(draftResponse).path("data").path("id").asLong();

        Post draft = postRepository.findById(postId).orElseThrow();
        assertTrue(draft.getContentHtml().contains("https://cdn.example.test/media/clip.mp4?token=abc"));
        assertTrue(draft.getContentHtml().contains("https://www.youtube-nocookie.com/embed/dQw4w9WgXcQ"));

        mockMvc.perform(put("/api/posts/{id}", postId).with(asOwner())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(videoPayload("PUBLISHED", content)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.contentHtml").value(org.hamcrest.Matchers.containsString("cdn.example.test/media/clip.mp4")));
        mockMvc.perform(get("/api/posts/{id}", postId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.contentHtml").value(org.hamcrest.Matchers.containsString("https://www.youtube-nocookie.com/embed/dQw4w9WgXcQ")));
    }

    private Post createThroughApi(String statusValue, boolean allowComments) throws Exception {
        String response = mockMvc.perform(post("/api/posts").with(asOwner())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(settingsPayload(statusValue, allowComments)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.allowComments").value(allowComments))
                .andReturn().getResponse().getContentAsString();
        long id = objectMapper.readTree(response).path("data").path("id").asLong();
        return postRepository.findById(id).orElseThrow();
    }

    private String settingsPayload(String status, boolean allowComments) throws Exception {
        return objectMapper.writeValueAsString(
                new PostSettingsRequest("Comment settings " + UUID.randomUUID(), "<p>Body</p>", status, allowComments));
    }

    private String videoPayload(String status, String content) throws Exception {
        return objectMapper.writeValueAsString(
                new PostSettingsRequest("Video test " + UUID.randomUUID(), content, status, true));
    }

    private Post createPublishedPost() {
        String suffix = UUID.randomUUID().toString();
        Post post = new Post();
        post.setAuthor(owner);
        post.setTitle("Status test " + suffix);
        post.setSlug("status-test-" + suffix);
        post.setContentHtml("<p>Initial content</p>");
        post.setStatus("PUBLISHED");
        return postRepository.saveAndFlush(post);
    }

    private String postPayload(String status) throws Exception {
        return objectMapper.writeValueAsString(new PostRequest("Created " + UUID.randomUUID(), "<p>Body</p>", status));
    }

    private String updatePayload(String status) throws Exception {
        return objectMapper.writeValueAsString(new PostRequest("Updated title", "<p>Updated body</p>", status));
    }

    private UserRequestPostProcessor asOwner() {
        return user(owner.getEmail()).authorities(() -> "ROLE_AUTHOR");
    }

    private record PostRequest(String title, String content, String status) {
        private PostRequest(String title, String content) {
            this(title, content, null);
        }
    }

    private record PostSettingsRequest(String title, String content, String status, boolean allowComments) {}
    private record CommentRequest(String content, Long parentId) {}
}
