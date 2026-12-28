package com.ats.privacy.application.event;

import com.ats.shared.messaging.IntegrationEvent;

import java.util.List;

/**
 * These services must erase the data of a candidate and confirm it (BRULE-28). Repeated until they do, so erasing
 * twice must do no harm. {@code pendingServices} are ErasureService names.
 */
public record CandidateErasureRequestedEvent(Long requestId, List<String> pendingServices) implements IntegrationEvent {

    @Override
    public String recordKey() {
        return "privacy-request-" + requestId;
    }
}
