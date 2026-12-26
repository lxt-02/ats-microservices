package com.ats.notification.domain.valueobject;

import java.time.Instant;

/**
 * A message to one internal user in the portal. {@code link} is a path of the portal, {@code type} the event or problem
 * it is about, {@code readAt} null until it is read.
 */
public record UserNotification(Long id, Long userId, String type, String title, String message, String link,
                               Long applicationId, Instant createdAt, Instant readAt) {
}
