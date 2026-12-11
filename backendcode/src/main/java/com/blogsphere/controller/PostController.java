package com.blogsphere.controller;

import com.blogsphere.dto.request.CreatePostRequest;
import com.blogsphere.dto.response.ApiResponse;
import com.blogsphere.dto.response.PostDetailDTO;
import com.blogsphere.dto.response.PostSummaryDTO;
import com.blogsphere.entity.User;
import com.blogsphere.service.AuthService;
import com.blogsphere.service.PostService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.Cookie;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.time.Duration;
import java.util.UUID;

@RestController
@RequestMapping("/api/posts")
public class PostController {

    @Autowired
    private PostService postService;

    @Autowired
    private AuthService authService;

    @GetMapping
    public ResponseEntity<ApiResponse<Page<PostSummaryDTO>>> getAllPosts(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String category,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Page<PostSummaryDTO> posts = postService.getAllPublishedPosts(search, category, page, size);
        return ResponseEntity.ok(ApiResponse.ok(posts));
    }

    @GetMapping("/featured")
    public ResponseEntity<ApiResponse<List<PostSummaryDTO>>> getFeaturedPosts() {
        List<PostSummaryDTO> posts = postService.getFeaturedPosts();
        return ResponseEntity.ok(ApiResponse.ok(posts));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<PostDetailDTO>> getPostById(
            @PathVariable Long id,
            HttpServletRequest request) {
        User currentUser = authService.getCurrentAuthenticatedUser();
        String viewerIdentity;
        ResponseEntity.BodyBuilder response = ResponseEntity.ok();
        if (currentUser != null) {
            viewerIdentity = "user:" + currentUser.getId();
        } else {
            String anonymousId = getAnonymousViewerId(request);
            viewerIdentity = "anonymous:" + anonymousId;
            boolean cookieAlreadySet = request.getCookies() != null && java.util.Arrays.stream(request.getCookies())
                    .anyMatch(cookie -> "blogsphere_viewer".equals(cookie.getName()) && anonymousId.equals(cookie.getValue()));
            if (!cookieAlreadySet) {
                ResponseCookie cookie = ResponseCookie.from("blogsphere_viewer", anonymousId)
                        .httpOnly(true)
                        .secure(request.isSecure())
                        .sameSite("Lax")
                        .path("/")
                        .maxAge(Duration.ofDays(365))
                        .build();
                response.header(HttpHeaders.SET_COOKIE, cookie.toString());
            }
        }
        PostDetailDTO post = postService.getPostDetails(id, viewerIdentity);
        return response.body(ApiResponse.ok(post));
    }

    private String getAnonymousViewerId(HttpServletRequest request) {
        if (request.getCookies() != null) {
            for (Cookie cookie : request.getCookies()) {
                if ("blogsphere_viewer".equals(cookie.getName())) {
                    try {
                        return UUID.fromString(cookie.getValue()).toString();
                    } catch (IllegalArgumentException ignored) {
                        break;
                    }
                }
            }
        }
        return UUID.randomUUID().toString();
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('AUTHOR', 'ADMIN')")
    public ResponseEntity<ApiResponse<PostDetailDTO>> createPost(@Valid @RequestBody CreatePostRequest request) {
        User currentUser = authService.getCurrentAuthenticatedUser();
        PostDetailDTO created = postService.createPost(request, currentUser);
        return ResponseEntity.ok(ApiResponse.ok("Post created successfully", created));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('AUTHOR', 'ADMIN')")
    public ResponseEntity<ApiResponse<PostDetailDTO>> updatePost(
            @PathVariable Long id,
            @Valid @RequestBody CreatePostRequest request) {
        User currentUser = authService.getCurrentAuthenticatedUser();
        PostDetailDTO updated = postService.updatePost(id, request, currentUser);
        return ResponseEntity.ok(ApiResponse.ok("Post updated successfully", updated));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('AUTHOR', 'ADMIN')")
    public ResponseEntity<ApiResponse<Void>> deletePost(@PathVariable Long id) {
        User currentUser = authService.getCurrentAuthenticatedUser();
        postService.deletePost(id, currentUser);
        return ResponseEntity.ok(ApiResponse.ok("Post deleted successfully", null));
    }
}
