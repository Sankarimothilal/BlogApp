package com.blogsphere.service;

import com.blogsphere.dto.request.CreateAuthorRequest;
import com.blogsphere.dto.response.AuthorRequestDTO;
import com.blogsphere.entity.*;
import com.blogsphere.exception.ResourceNotFoundException;
import com.blogsphere.repository.AuthorRequestRepository;
import com.blogsphere.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class AuthorRequestService {
    @Autowired private AuthorRequestRepository authorRequestRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private NotificationService notificationService;

    @Transactional
    public AuthorRequestDTO submit(User authenticatedUser, CreateAuthorRequest request) {
        User user = userRepository.findByIdForUpdate(authenticatedUser.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        if (user.getRole() != Role.ROLE_READER) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only readers can request author access");
        }
        if (authorRequestRepository.existsByUserAndStatus(user, AuthorRequestStatus.PENDING)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You already have a pending author request");
        }
        String reason = request.getReason().trim();
        AuthorRequest saved = authorRequestRepository.save(new AuthorRequest(user, reason));
        String targetUrl = "/admin-dashboard.html?tab=author-requests&requestId=" + saved.getId();
        for (User admin : userRepository.findByRole(Role.ROLE_ADMIN)) {
            notificationService.createNotification(admin, user, "AUTHOR_REQUEST_SUBMITTED",
                    user.getFullName() + " requested Author access.", targetUrl);
        }
        return AuthorRequestDTO.from(saved);
    }

    @Transactional(readOnly = true)
    public AuthorRequestDTO getLatestFor(User authenticatedUser) {
        return authorRequestRepository.findFirstByUserOrderByCreatedAtDesc(authenticatedUser)
                .map(AuthorRequestDTO::from).orElse(null);
    }

    @Transactional(readOnly = true)
    public List<AuthorRequestDTO> getPendingRequests() {
        return authorRequestRepository.findByStatusOrderByCreatedAtAsc(AuthorRequestStatus.PENDING)
                .stream().map(AuthorRequestDTO::from).toList();
    }

    @Transactional
    public AuthorRequestDTO decide(Long id, AuthorRequestStatus decision, User admin) {
        if (admin == null || admin.getRole() != Role.ROLE_ADMIN) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only administrators can review author requests");
        }
        if (decision != AuthorRequestStatus.APPROVED && decision != AuthorRequestStatus.REJECTED) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Decision must be APPROVED or REJECTED");
        }
        AuthorRequest request = authorRequestRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Author request not found"));
        if (request.getUser().getId().equals(admin.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You cannot review your own author request");
        }
        if (request.getStatus() != AuthorRequestStatus.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This author request has already been reviewed");
        }

        User requester = request.getUser();
        if (decision == AuthorRequestStatus.APPROVED) requester.setRole(Role.ROLE_AUTHOR);
        request.setStatus(decision);
        request.setReviewedAt(LocalDateTime.now());
        userRepository.save(requester);
        AuthorRequest saved = authorRequestRepository.save(request);

        boolean approved = decision == AuthorRequestStatus.APPROVED;
        notificationService.createNotification(requester, admin,
                approved ? "AUTHOR_REQUEST_APPROVED" : "AUTHOR_REQUEST_REJECTED",
                approved ? "Your request to become an author was approved." : "Your request to become an author was declined.",
                "/dashboard.html");
        return AuthorRequestDTO.from(saved);
    }
}
