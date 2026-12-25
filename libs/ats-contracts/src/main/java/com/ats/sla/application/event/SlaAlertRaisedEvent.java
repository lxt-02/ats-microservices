package com.ats.sla.application.event;

/**
 * An application is close to or past the time limit of its stage (function 27). {@code level} is an AlertLevel name;
 * {@code recipientUserId} is null for the HR director, who only gets the email.
 */
public record SlaAlertRaisedEvent(Long alertId, Long applicationId, Long jobId, String stage, String level,
                                  Long recipientUserId) {
}
