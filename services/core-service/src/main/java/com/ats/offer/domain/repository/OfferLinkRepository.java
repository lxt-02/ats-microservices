package com.ats.offer.domain.repository;

import java.time.Instant;
import java.util.Optional;

/** BRULE-20: one-time links, of which only the hash of the token is stored. */
public interface OfferLinkRepository {

    void save(String tokenHash, Link link, Instant now);

    Optional<Link> find(String tokenHash);

    /** {@code approvalId} is null for the candidate's link. */
    record Link(Long offerId, Long approvalId) {
    }
}
