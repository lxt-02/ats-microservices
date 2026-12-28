package com.ats.privacy.application.event;

import com.ats.shared.messaging.IntegrationEvent;

/** A service has erased the data of a candidate. {@code service} is an ErasureService name. */
public record CandidateErasureConfirmedEvent(Long requestId, String service) implements IntegrationEvent {

    @Override
    public String recordKey() {
        return "privacy-request-" + requestId;
    }
}
