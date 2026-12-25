package com.ats.offer.domain.repository;

import com.ats.offer.domain.aggregate.OfferPolicy;

import java.time.Instant;

public interface OfferPolicyRepository {

    OfferPolicy load();

    /** Replaces the policy and records the old and new values. */
    void save(OfferPolicy policy, String actor, Instant now);
}
