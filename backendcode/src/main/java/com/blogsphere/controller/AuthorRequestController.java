package com.blogsphere.controller;

import com.blogsphere.dto.request.CreateAuthorRequest;
import com.blogsphere.dto.response.ApiResponse;
import com.blogsphere.dto.response.AuthorRequestDTO;
import com.blogsphere.entity.AuthorRequestStatus;
import com.blogsphere.entity.User;
import com.blogsphere.service.AuthService;
import com.blogsphere.service.AuthorRequestService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
public class AuthorRequestController {
    private final AuthorRequestService authorRequestService;
    private final AuthService authService;

    public AuthorRequestController(AuthorRequestService authorRequestService, AuthService authService) {
        this.authorRequestService = authorRequestService;
        this.authService = authService;
    }

    @PostMapping("/api/users/me/author-requests")
    public ResponseEntity<ApiResponse<AuthorRequestDTO>> submit(@Valid @RequestBody CreateAuthorRequest request) {
        User user = authService.getCurrentAuthenticatedUser();
        return ResponseEntity.ok(ApiResponse.ok("Author request submitted", authorRequestService.submit(user, request)));
    }

    @GetMapping("/api/users/me/author-requests")
    public ResponseEntity<ApiResponse<AuthorRequestDTO>> getMine() {
        User user = authService.getCurrentAuthenticatedUser();
        return ResponseEntity.ok(ApiResponse.ok(authorRequestService.getLatestFor(user)));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/api/admin/author-requests")
    public ResponseEntity<ApiResponse<List<AuthorRequestDTO>>> getPending() {
        return ResponseEntity.ok(ApiResponse.ok(authorRequestService.getPendingRequests()));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/api/admin/author-requests/{id}")
    public ResponseEntity<ApiResponse<AuthorRequestDTO>> decide(
            @PathVariable Long id, @RequestBody Map<String, String> body) {
        User admin = authService.getCurrentAuthenticatedUser();
        AuthorRequestStatus status;
        String decision = body == null ? null : body.get("status");
        try {
            status = AuthorRequestStatus.valueOf(decision == null ? "" : decision.trim().toUpperCase());
        } catch (IllegalArgumentException error) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.BAD_REQUEST, "Decision must be APPROVED or REJECTED");
        }
        return ResponseEntity.ok(ApiResponse.ok(authorRequestService.decide(id, status, admin)));
    }
}
