package com.ats.offer.application.event;

import com.ats.shared.messaging.IntegrationEvent;

/** The offer email with its link goes to the candidate. */
public record OfferSentEvent(Long offerId, Long applicationId, Long jobId) implements IntegrationEvent {

    @Override
    public String recordKey() {
        return "application-" + applicationId;
    }
}
