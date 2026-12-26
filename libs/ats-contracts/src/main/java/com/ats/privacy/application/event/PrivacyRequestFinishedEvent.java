package com.ats.privacy.application.event;

import com.ats.shared.messaging.IntegrationEvent;

/** An erasure is complete, or was refused by an admin: the candidate gets the last email. */
public record PrivacyRequestFinishedEvent(Long requestId, String status) implements IntegrationEvent {

    @Override
    public String recordKey() {
        return "privacy-request-" + requestId;
    }
}
