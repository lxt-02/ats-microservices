package com.ats.notification.application.response;

import java.time.Instant;

/** BRULE-07 audit entry. {@code body} is omitted from lists. */
public record EmailLogResponse(Long id, String type, int templateVersion, String recipient, String subject,
                               String body, Long applicationId, Long interviewId, String status, int attempts,
                               String lastError, Instant nextAttemptAt, Instant sentAt, Instant createdAt) {
}
