package com.blogsphere.controller;

import com.blogsphere.entity.User;
import com.blogsphere.service.AuthService;
import com.blogsphere.service.NotificationService;
import com.blogsphere.service.NotificationSseService;
import com.blogsphere.security.JwtUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import java.util.List;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
public class NotificationStreamController {

    @Autowired
    private AuthService authService;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private NotificationSseService notificationSseService;

    @Autowired
    private JwtUtils jwtUtils;

    @GetMapping(value = "/api/users/notifications/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamNotifications(
            @RequestHeader("Authorization") String authorization,
            @RequestHeader(value = "Last-Event-ID", required = false) String lastEventIdHeader) {
        if (!authorization.startsWith("Bearer ")) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "A valid bearer token is required.");
        }
        String token = authorization.substring("Bearer ".length());
        if (!jwtUtils.validateJwtToken(token)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "A valid bearer token is required.");
        }

        User currentUser = authService.getCurrentAuthenticatedUser();
        if (currentUser == null || !currentUser.getEmail().equalsIgnoreCase(jwtUtils.getUserNameFromJwtToken(token))) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "A valid bearer token is required.");
        }

        Long lastEventId = parseLastEventId(lastEventIdHeader);

        return notificationSseService.subscribe(
                currentUser.getId(),
                notificationSseService.fingerprintToken(token),
                () -> notificationService.getUnreadCount(currentUser),
                () -> lastEventId == null ? List.of() : notificationService.getNotificationsAfter(currentUser, lastEventId));
    }

    private Long parseLastEventId(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            long id = Long.parseLong(value);
            return id > 0 ? id : null;
        } catch (NumberFormatException exception) {
            return null;
        }
    }
}
