package com.ats.notification.infrastructure.persistence.record;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** Row of table {@code email_logs}. */
@Getter
@Setter
@NoArgsConstructor
public class EmailLogRecord {

    private Long id;
    private String emailType;
    private Integer templateVersion;
    private String recipient;
    private String subject;
    private String bodyHtml;
    private Long applicationId;
    private Long interviewId;
    private String attachments;
    private String eventId;
    private String status;
    private Integer attempts;
    private String lastError;
    private Instant nextAttemptAt;
    private Instant sentAt;
    private Instant createdAt;
    private String createdBy;
}
