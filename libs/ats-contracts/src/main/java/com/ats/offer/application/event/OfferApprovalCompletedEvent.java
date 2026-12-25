package com.ats.offer.application.event;

/** The last level approved, or one level rejected: the recruiter is told. */
public record OfferApprovalCompletedEvent(Long offerId, Long applicationId, Long jobId, boolean approved) {
}
