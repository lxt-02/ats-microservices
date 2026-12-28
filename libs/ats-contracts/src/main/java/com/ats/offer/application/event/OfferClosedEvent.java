package com.ats.offer.application.event;

import com.ats.shared.messaging.IntegrationEvent;

/** A sent offer ended. {@code outcome}: ACCEPTED, DECLINED, EXPIRED or WITHDRAWN. */
public record OfferClosedEvent(Long offerId, Long applicationId, Long jobId, String outcome) implements IntegrationEvent {

    @Override
    public String recordKey() {
        return "application-" + applicationId;
    }
}
