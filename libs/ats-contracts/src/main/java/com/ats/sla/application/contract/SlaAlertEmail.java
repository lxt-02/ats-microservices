package com.ats.sla.application.contract;

/** What the alert email needs. Only given over the internal API. */
public record SlaAlertEmail(Long alertId, Long applicationId, String recipientEmail, String recipientName,
                            String jobTitle, String level, String message) {
}
