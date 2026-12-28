package com.ats.offer.application.event;

import com.ats.shared.messaging.IntegrationEvent;

/** The last level approved, or one level rejected: the recruiter is told. */
public record OfferApprovalCompletedEvent(Long offerId, Long applicationId, Long jobId, boolean approved) implements IntegrationEvent {

    @Override
    public String recordKey() {
        return "application-" + applicationId;
    }
}
