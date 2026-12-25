package com.ats.privacy.application.event;

/** An erasure is complete, or was refused by an admin: the candidate gets the last email. */
public record PrivacyRequestFinishedEvent(Long requestId, String status) {
}
