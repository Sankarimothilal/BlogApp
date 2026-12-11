package com.blogsphere.service;

import com.blogsphere.dto.request.CreateAuthorRequest;
import com.blogsphere.entity.AuthorRequest;
import com.blogsphere.entity.AuthorRequestStatus;
import com.blogsphere.entity.Role;
import com.blogsphere.entity.User;
import com.blogsphere.repository.AuthorRequestRepository;
import com.blogsphere.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthorRequestServiceTest {
    @Mock private AuthorRequestRepository authorRequestRepository;
    @Mock private UserRepository userRepository;
    @Mock private NotificationService notificationService;
    @InjectMocks private AuthorRequestService service;

    private User user(long id, Role role) {
        User user = new User("Reader " + id, "reader" + id + "@example.test", "hash", role);
        user.setId(id);
        return user;
    }

    private CreateAuthorRequest request(String reason) {
        CreateAuthorRequest request = new CreateAuthorRequest();
        request.setReason(reason);
        return request;
    }

    @Test
    void readerCanSubmitAReasonedPendingRequest() {
        User reader = user(10, Role.ROLE_READER);
        User admin = user(11, Role.ROLE_ADMIN);
        when(userRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(reader));
        when(userRepository.findByRole(Role.ROLE_ADMIN)).thenReturn(java.util.List.of(admin));
        when(authorRequestRepository.save(any(AuthorRequest.class))).thenAnswer(call -> {
            AuthorRequest saved = call.getArgument(0);
            saved.setId(20L);
            return saved;
        });

        var result = service.submit(reader, request(" I want to write about science. "));

        assertEquals("PENDING", result.getStatus());
        assertEquals("I want to write about science.", result.getReason());
        assertEquals(10L, result.getUserId());
        verify(notificationService).createNotification(admin, reader, "AUTHOR_REQUEST_SUBMITTED",
                "Reader 10 requested Author access.", "/admin-dashboard.html?tab=author-requests&requestId=20");
    }

    @Test
    void duplicatePendingRequestIsRejected() {
        User reader = user(10, Role.ROLE_READER);
        when(userRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(reader));
        when(authorRequestRepository.existsByUserAndStatus(reader, AuthorRequestStatus.PENDING)).thenReturn(true);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.submit(reader, request("Another reason")));

        assertEquals(409, error.getStatusCode().value());
        verify(authorRequestRepository, never()).save(any());
    }

    @Test
    void adminApprovalChangesRoleAndNotifiesRequester() {
        User reader = user(10, Role.ROLE_READER);
        User admin = user(11, Role.ROLE_ADMIN);
        AuthorRequest request = new AuthorRequest(reader, "Writing experience");
        request.setId(20L);
        when(authorRequestRepository.findByIdForUpdate(20L)).thenReturn(Optional.of(request));
        when(authorRequestRepository.save(request)).thenReturn(request);

        var result = service.decide(20L, AuthorRequestStatus.APPROVED, admin);

        assertEquals(Role.ROLE_AUTHOR, reader.getRole());
        assertEquals("APPROVED", result.getStatus());
        verify(userRepository).save(reader);
        verify(notificationService).createNotification(reader, admin, "AUTHOR_REQUEST_APPROVED",
                "Your request to become an author was approved.", "/dashboard.html");
    }

    @Test
    void adminRejectionKeepsReaderRoleAndNotifiesRequester() {
        User reader = user(10, Role.ROLE_READER);
        User admin = user(11, Role.ROLE_ADMIN);
        AuthorRequest request = new AuthorRequest(reader, "Writing experience");
        request.setId(20L);
        when(authorRequestRepository.findByIdForUpdate(20L)).thenReturn(Optional.of(request));
        when(authorRequestRepository.save(request)).thenReturn(request);

        var result = service.decide(20L, AuthorRequestStatus.REJECTED, admin);

        assertEquals(Role.ROLE_READER, reader.getRole());
        assertEquals("REJECTED", result.getStatus());
        verify(notificationService).createNotification(reader, admin, "AUTHOR_REQUEST_REJECTED",
                "Your request to become an author was declined.", "/dashboard.html");
    }

    @Test
    void nonAdminCannotReviewAnotherUsersRequest() {
        User reader = user(10, Role.ROLE_READER);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.decide(20L, AuthorRequestStatus.APPROVED, reader));

        assertEquals(403, error.getStatusCode().value());
        verify(authorRequestRepository, never()).findByIdForUpdate(any());
    }

    @Test
    void administratorCannotReviewTheirOwnRequest() {
        User admin = user(10, Role.ROLE_ADMIN);
        AuthorRequest request = new AuthorRequest(admin, "I should not have been able to request");
        request.setId(20L);
        when(authorRequestRepository.findByIdForUpdate(20L)).thenReturn(Optional.of(request));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.decide(20L, AuthorRequestStatus.APPROVED, admin));

        assertEquals(403, error.getStatusCode().value());
        assertEquals(AuthorRequestStatus.PENDING, request.getStatus());
    }
}
