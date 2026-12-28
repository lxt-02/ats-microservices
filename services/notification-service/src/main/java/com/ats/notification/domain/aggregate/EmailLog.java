package com.ats.notification.domain.aggregate;

import com.ats.notification.domain.enums.EmailStatus;
import com.ats.notification.domain.enums.EmailType;
import com.ats.notification.domain.valueobject.AttachmentRef;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * One automated email and its delivery (BRULE-07 audit: recipient, subject, time, status, template version).
 * BRULE-15: a failed delivery is retried 3 times after 1, 5 and 15 minutes, then marked FAILED for admin review.
 */
public class EmailLog {

    public static final List<Duration> RETRY_DELAYS = List.of(Duration.ofMinutes(1), Duration.ofMinutes(5),
            Duration.ofMinutes(15));
    private static final int MAX_ERROR = 1000;

    private final Long id;
    private final EmailType type;
    private final int templateVersion;
    private final String recipient;
    private final String subject;
    private final String bodyHtml;
    private final Long applicationId;
    private final Long interviewId;
    private final List<AttachmentRef> attachments;
    private final String eventId;
    private EmailStatus status;
    private int attempts;
    private String lastError;
    private Instant nextAttemptAt;
    private Instant sentAt;
    private final Instant createdAt;
    private final String createdBy;

    private EmailLog(Long id, EmailType type, int templateVersion, String recipient, String subject, String bodyHtml,
                     Long applicationId, Long interviewId, List<AttachmentRef> attachments, String eventId, EmailStatus status,
                     int attempts, String lastError, Instant nextAttemptAt, Instant sentAt, Instant createdAt,
                     String createdBy) {
        this.id = id;
        this.type = Objects.requireNonNull(type);
        this.templateVersion = templateVersion;
        this.recipient = recipient;
        this.subject = subject;
        this.bodyHtml = bodyHtml;
        this.applicationId = applicationId;
        this.interviewId = interviewId;
        this.eventId = eventId;
        this.attachments = attachments == null ? List.of() : List.copyOf(attachments);
        this.status = Objects.requireNonNull(status);
        this.attempts = attempts;
        this.lastError = lastError;
        this.nextAttemptAt = nextAttemptAt;
        this.sentAt = sentAt;
        this.createdAt = createdAt;
        this.createdBy = createdBy;
    }

    public static EmailLog queue(EmailType type, int templateVersion, String recipient, String subject,
                                 String storedBody, Long applicationId, Long interviewId,
                                 List<AttachmentRef> attachments, String eventId, String actor, Instant now) {
        return new EmailLog(null, type, templateVersion, recipient, subject, storedBody, applicationId, interviewId,
                attachments, eventId, EmailStatus.PENDING, 0, null, now, null, now, actor);
    }

    /** Not sent on purpose; nothing to retry. */
    public static EmailLog skipped(EmailType type, int templateVersion, String recipient, String subject,
                                   String storedBody, Long applicationId, Long interviewId, String reason,
                                   String eventId, String actor, Instant now) {
        return new EmailLog(null, type, templateVersion, recipient, subject, storedBody, applicationId, interviewId,
                List.of(), eventId, EmailStatus.SKIPPED, 0, reason, null, null, now, actor);
    }

    public static EmailLog restore(Long id, EmailType type, int templateVersion, String recipient, String subject,
                                   String bodyHtml, Long applicationId, Long interviewId,
                                   List<AttachmentRef> attachments, String eventId, EmailStatus status, int attempts,
                                   String lastError, Instant nextAttemptAt, Instant sentAt, Instant createdAt,
                                   String createdBy) {
        return new EmailLog(id, type, templateVersion, recipient, subject, bodyHtml, applicationId, interviewId,
                attachments, eventId, status, attempts, lastError, nextAttemptAt, sentAt, createdAt, createdBy);
    }

    public boolean isDue(Instant now) {
        return status == EmailStatus.PENDING && (nextAttemptAt == null || !nextAttemptAt.isAfter(now));
    }

    public void markSent(Instant now) {
        attempts++;
        status = EmailStatus.SENT;
        sentAt = now;
        nextAttemptAt = null;
        lastError = null;
    }

    /** Records a failed attempt and plans the next one, or gives up. */
    public void markFailed(String error, Instant now) {
        attempts++;
        lastError = error == null ? "Unknown error" : error.substring(0, Math.min(error.length(), MAX_ERROR));
        int retriesDone = attempts - 1;
        if (!canBeSentAgain() || retriesDone >= RETRY_DELAYS.size()) {
            status = EmailStatus.FAILED;
            nextAttemptAt = null;
        } else {
            status = EmailStatus.PENDING;
            nextAttemptAt = now.plus(RETRY_DELAYS.get(retriesDone));
        }
    }

    /** The content of a sensitive email is not stored: only an event can prepare it again. */
    public boolean canBeSentAgain() {
        return !type.isSensitive() || eventId != null;
    }

    public void markSkipped(String reason) {
        status = EmailStatus.SKIPPED;
        lastError = reason;
        nextAttemptAt = null;
    }

    /** Admin "send again" of a failed email: three more automatic retries. */
    public void requeue(Instant now) {
        status = EmailStatus.PENDING;
        attempts = 0;
        nextAttemptAt = now;
    }

    public Long getId() { return id; }
    public EmailType getType() { return type; }
    public int getTemplateVersion() { return templateVersion; }
    public String getRecipient() { return recipient; }
    public String getSubject() { return subject; }
    public String getBodyHtml() { return bodyHtml; }
    public Long getApplicationId() { return applicationId; }
    public Long getInterviewId() { return interviewId; }
    public List<AttachmentRef> getAttachments() { return attachments; }
    public String getEventId() { return eventId; }
    public EmailStatus getStatus() { return status; }
    public int getAttempts() { return attempts; }
    public String getLastError() { return lastError; }
    public Instant getNextAttemptAt() { return nextAttemptAt; }
    public Instant getSentAt() { return sentAt; }
    public Instant getCreatedAt() { return createdAt; }
    public String getCreatedBy() { return createdBy; }
}
