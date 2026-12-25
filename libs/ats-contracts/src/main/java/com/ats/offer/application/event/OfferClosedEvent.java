package com.ats.offer.application.event;

/** A sent offer ended. {@code outcome}: ACCEPTED, DECLINED, EXPIRED or WITHDRAWN. */
public record OfferClosedEvent(Long offerId, Long applicationId, Long jobId, String outcome) {
}
