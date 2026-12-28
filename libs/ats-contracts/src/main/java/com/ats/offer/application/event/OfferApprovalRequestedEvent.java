package com.ats.offer.application.event;

import com.ats.shared.messaging.IntegrationEvent;

/** It is this approver's turn. {@code reminder}: no decision for 2 business days, the recruiter is told as well. */
public record OfferApprovalRequestedEvent(Long offerId, Long applicationId, Long jobId, Long approvalId,
                                          boolean reminder) implements IntegrationEvent {

    @Override
    public String recordKey() {
        return "application-" + applicationId;
    }
}
