package com.ats.privacy.application.contract;

/** The last email of a request: the data is removed (MSG-PRIV-002), or why the request was refused. */
public record PrivacyAnswerEmail(Long requestId, String recipientEmail, String status, String message) {
}
