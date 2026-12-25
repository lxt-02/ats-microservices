package com.ats.offer.domain.valueobject;

import com.ats.offer.domain.enums.OfferStatus;

import java.time.Instant;

/** Audit record of a status change; {@code from} is null for a new offer. */
public record OfferTransition(OfferStatus from, OfferStatus to, String note, String actor, Instant at) {
}
