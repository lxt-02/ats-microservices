package com.ats.offer.application.event;

/** It is this approver's turn. {@code reminder}: no decision for 2 business days, the recruiter is told as well. */
public record OfferApprovalRequestedEvent(Long offerId, Long applicationId, Long jobId, Long approvalId,
                                          boolean reminder) {
}
