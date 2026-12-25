package com.ats.offer.domain.repository;

import com.ats.offer.domain.aggregate.Offer;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface OfferRepository {

    /** Saves the offer with its approval steps and audit trail; refused when it changed since it was read. */
    Offer save(Offer offer);

    Optional<Offer> findById(Long id);

    /** Nobody else can change the offer until the transaction ends, so the first of two outcomes is final. */
    Optional<Offer> lockById(Long id);

    /** The open offer of an application, locked like {@link #lockById}. */
    Optional<Offer> lockOpen(Long applicationId);

    /** Every version, newest first. */
    List<Offer> findByApplicationId(Long applicationId);

    /** BRULE-28: every free text about the candidate. */
    void eraseNotes(Long applicationId);

    /** Offers waiting for this user's decision, oldest first. */
    List<Offer> findWaitingFor(Long approverUserId);

    List<Long> findExpiredIds(Instant now, int limit);

    /** Offers whose current approver was asked before {@code askedBefore} and not reminded yet. */
    List<Long> findIdsToRemind(Instant askedBefore, int limit);
}
