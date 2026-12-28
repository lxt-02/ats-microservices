package com.ats.privacy.application.event;

import com.ats.shared.messaging.IntegrationEvent;

/** Somebody with data in the system asked for a link to "My personal data" (UC-01.14). */
public record PrivacyLinkRequestedEvent(Long linkId) implements IntegrationEvent {

    @Override
    public String recordKey() {
        return "privacy-link-" + linkId;
    }
}
