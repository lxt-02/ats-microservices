package com.ats.privacy.application.event;

import com.ats.shared.messaging.IntegrationEvent;

import java.util.List;

/** Admins are told that these services have not confirmed an erasure within 24 hours. */
public record PrivacyRequestDelayedEvent(Long requestId, List<String> pendingServices) implements IntegrationEvent {

    @Override
    public String recordKey() {
        return "privacy-request-" + requestId;
    }
}
