package com.ats.offer.application.event;

/** The offer email with its link goes to the candidate. */
public record OfferSentEvent(Long offerId, Long applicationId, Long jobId) {
}
