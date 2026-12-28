package com.ats.notification.application.response;

import com.ats.notification.domain.valueobject.UserNotification;

import java.time.Instant;

public record UserNotificationResponse(Long id, String type, String title, String message, String link,
                                       Long applicationId, Instant createdAt, boolean read) {

    public static UserNotificationResponse of(UserNotification notification) {
        return new UserNotificationResponse(notification.id(), notification.type(), notification.title(),
                notification.message(), notification.link(), notification.applicationId(), notification.createdAt(),
                notification.readAt() != null);
    }
}
