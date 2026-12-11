package com.blogsphere.dto.response;

import com.blogsphere.entity.Notification;

import java.time.LocalDateTime;

public record NotificationEventDTO(
        Long id,
        String type,
        String message,
        Long actorId,
        String actorName,
        String targetUrl,
        boolean isRead,
        LocalDateTime createdAt) {

    public static NotificationEventDTO from(Notification notification) {
        return new NotificationEventDTO(
                notification.getId(),
                notification.getType(),
                notification.getMessage(),
                notification.getActor() == null ? null : notification.getActor().getId(),
                notification.getActor() == null ? null : notification.getActor().getFullName(),
                notification.getTargetUrl(),
                notification.isRead(),
                notification.getCreatedAt());
    }
}
