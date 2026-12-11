package com.blogsphere.service;

import com.blogsphere.dto.response.NotificationEventDTO;
import com.blogsphere.entity.Notification;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

@Service
public class NotificationSseService {

    private final ConcurrentMap<Long, Set<Connection>> connectionsByUser = new ConcurrentHashMap<>();

    protected SseEmitter createEmitter() {
        return new SseEmitter(0L);
    }

    public SseEmitter subscribe(Long userId, String tokenFingerprint, LongSupplier unreadCount,
                                Supplier<List<Notification>> missedNotifications) {
        SseEmitter emitter = createEmitter();
        Connection connection = new Connection(emitter, tokenFingerprint);
        connectionsByUser.computeIfAbsent(userId, ignored -> ConcurrentHashMap.newKeySet()).add(connection);

        emitter.onCompletion(() -> removeConnection(userId, connection));
        emitter.onTimeout(() -> removeAndComplete(userId, connection));
        emitter.onError(error -> removeConnection(userId, connection));

        try {
            emitter.send(SseEmitter.event().name("unread-count").data(unreadCount.getAsLong()));
            for (Notification notification : missedNotifications.get()) {
                sendNotification(connection, notification);
            }
        } catch (Exception exception) {
            removeAndComplete(userId, connection);
        }
        return emitter;
    }

    public void publish(Notification notification) {
        Long recipientId = notification.getRecipient().getId();
        Set<Connection> activeConnections = connectionsByUser.get(recipientId);
        if (activeConnections == null || activeConnections.isEmpty()) return;

        try {
            NotificationEventDTO payload = NotificationEventDTO.from(notification);
            for (Connection connection : activeConnections) {
                try {
                    sendNotification(connection, notification, payload);
                } catch (Exception exception) {
                    removeAndComplete(recipientId, connection);
                }
            }
        } catch (RuntimeException ignored) {
            // Real-time delivery must not change the result of notification persistence.
        }
    }

    private void sendNotification(Connection connection, Notification notification) throws Exception {
        sendNotification(connection, notification, NotificationEventDTO.from(notification));
    }

    private void sendNotification(Connection connection, Notification notification, NotificationEventDTO payload)
            throws Exception {
        connection.emitter.send(SseEmitter.event()
                .name("notification")
                .id(String.valueOf(notification.getId()))
                .data(payload));
    }

    public void closeConnectionsForToken(String token) {
        String fingerprint = fingerprintToken(token);
        connectionsByUser.forEach((userId, activeConnections) -> activeConnections.stream()
                .filter(connection -> connection.tokenFingerprint.equals(fingerprint))
                .toList()
                .forEach(connection -> removeAndComplete(userId, connection)));
    }

    public String fingerprintToken(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable.", exception);
        }
    }

    @Scheduled(fixedDelay = 25_000L)
    public void sendHeartbeats() {
        connectionsByUser.forEach((userId, activeConnections) -> activeConnections.forEach(connection -> {
            try {
                connection.emitter.send(SseEmitter.event().name("heartbeat").data("keep-alive"));
            } catch (Exception exception) {
                removeAndComplete(userId, connection);
            }
        }));
    }

    private void removeAndComplete(Long userId, Connection connection) {
        removeConnection(userId, connection);
        try {
            connection.emitter.complete();
        } catch (RuntimeException ignored) {
            // The servlet response may already have closed.
        }
    }

    private void removeConnection(Long userId, Connection connection) {
        connectionsByUser.computeIfPresent(userId, (key, activeConnections) -> {
            activeConnections.remove(connection);
            return activeConnections.isEmpty() ? null : activeConnections;
        });
    }

    private record Connection(SseEmitter emitter, String tokenFingerprint) {}
}
