package com.blogsphere.controller;

import com.blogsphere.dto.request.ChangePasswordRequest;
import com.blogsphere.dto.request.UpdateProfileRequest;
import com.blogsphere.dto.response.*;
import com.blogsphere.entity.Notification;
import com.blogsphere.entity.User;
import com.blogsphere.exception.ResourceNotFoundException;
import com.blogsphere.repository.UserRepository;
import com.blogsphere.service.*;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/users")
public class UserController {

    @Autowired
    private DashboardService dashboardService;

    @Autowired
    private AuthService authService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PostService postService;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private InteractionService interactionService;

    @Autowired
    private FileStorageService fileStorageService;

    @GetMapping("/dashboard")
    public ResponseEntity<ApiResponse<UserDashboardStatsDTO>> getUserDashboard(
            @RequestParam(defaultValue = "7d") String range) {
        User currentUser = authService.getCurrentAuthenticatedUser();
        return ResponseEntity.ok(ApiResponse.ok(dashboardService.getUserDashboard(currentUser, range)));
    }

    @GetMapping("/reader-dashboard")
    public ResponseEntity<ApiResponse<ReaderDashboardDTO>> getReaderDashboard() {
        User currentUser = authService.getCurrentAuthenticatedUser();
        return ResponseEntity.ok(ApiResponse.ok(dashboardService.getReaderDashboard(currentUser)));
    }

    @GetMapping("/me/reports")
    public ResponseEntity<ApiResponse<Page<ReportHistoryDTO>>> getMyReports(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        User currentUser = authService.getCurrentAuthenticatedUser();
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 50);
        Page<ReportHistoryDTO> reports = interactionService.getUserReports(
                currentUser, PageRequest.of(safePage, safeSize, Sort.by("createdAt").descending()));
        return ResponseEntity.ok(ApiResponse.ok(reports));
    }

    @GetMapping("/authors")
    public ResponseEntity<ApiResponse<List<UserSummaryDTO>>> getAuthors() {
        User currentUser = authService.getCurrentAuthenticatedUser();
        return ResponseEntity.ok(ApiResponse.ok(dashboardService.getAllAuthors(currentUser)));
    }

    @GetMapping("/{id}/profile")
    public ResponseEntity<ApiResponse<AuthorProfileDTO>> getAuthorProfile(@PathVariable Long id) {
        User author = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Author not found"));
        User currentUser = authService.getCurrentAuthenticatedUser();
        return ResponseEntity.ok(ApiResponse.ok(dashboardService.getAuthorProfile(author, currentUser)));
    }

    @GetMapping("/{id}/posts")
    public ResponseEntity<ApiResponse<Page<PostSummaryDTO>>> getAuthorPosts(
            @PathVariable Long id,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        User author = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Author not found"));
        User currentUser = authService.getCurrentAuthenticatedUser();
        return ResponseEntity.ok(ApiResponse.ok(postService.getPostsByAuthor(author, status, page, size, currentUser)));
    }

    @GetMapping("/me/posts")
    public ResponseEntity<ApiResponse<Page<PostSummaryDTO>>> getMyPosts(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        User currentUser = authService.getCurrentAuthenticatedUser();
        return ResponseEntity.ok(ApiResponse.ok(
                postService.getPostsByAuthor(currentUser, status, page, size, currentUser)));
    }

    @PutMapping("/profile")
    public ResponseEntity<ApiResponse<UserSummaryDTO>> updateProfile(@RequestBody UpdateProfileRequest request) {
        User currentUser = authService.getCurrentAuthenticatedUser();
        User updated = dashboardService.updateProfile(currentUser, request);
        return ResponseEntity.ok(ApiResponse.ok("Profile updated successfully", dashboardService.mapToUserSummary(updated, updated)));
    }

    @PostMapping("/profile/avatar")
    public ResponseEntity<ApiResponse<UserSummaryDTO>> uploadProfileAvatar(@RequestParam("file") MultipartFile file) {
        User currentUser = authService.getCurrentAuthenticatedUser();
        currentUser.setAvatarUrl(fileStorageService.storeAvatar(file));
        User updated = userRepository.save(currentUser);
        return ResponseEntity.ok(ApiResponse.ok("Profile image updated successfully", dashboardService.mapToUserSummary(updated, updated)));
    }

    @PutMapping("/password")
    public ResponseEntity<ApiResponse<Void>> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        User currentUser = authService.getCurrentAuthenticatedUser();
        dashboardService.changePassword(currentUser, request);
        return ResponseEntity.ok(ApiResponse.ok("Password changed successfully", null));
    }

    @GetMapping("/notifications")
    public ResponseEntity<ApiResponse<List<Notification>>> getNotifications() {
        User currentUser = authService.getCurrentAuthenticatedUser();
        return ResponseEntity.ok(ApiResponse.ok(notificationService.getUserNotifications(currentUser)));
    }

    @PutMapping("/notifications/{id}/read")
    public ResponseEntity<ApiResponse<Void>> markNotificationRead(@PathVariable Long id) {
        User currentUser = authService.getCurrentAuthenticatedUser();
        notificationService.markAsRead(id, currentUser);
        return ResponseEntity.ok(ApiResponse.ok("Marked as read", null));
    }

    @PutMapping("/notifications/read-all")
    public ResponseEntity<ApiResponse<Void>> markAllNotificationsRead() {
        User currentUser = authService.getCurrentAuthenticatedUser();
        notificationService.markAllAsRead(currentUser);
        return ResponseEntity.ok(ApiResponse.ok("All marked as read", null));
    }
}
