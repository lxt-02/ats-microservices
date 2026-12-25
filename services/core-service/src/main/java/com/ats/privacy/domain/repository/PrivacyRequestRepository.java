package com.ats.privacy.domain.repository;

import com.ats.privacy.domain.aggregate.PrivacyRequest;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface PrivacyRequestRepository {

    PrivacyRequest save(PrivacyRequest request);

    Optional<PrivacyRequest> findById(Long id);

    /** The request cannot change until the transaction ends. */
    Optional<PrivacyRequest> lockById(Long id);

    /** Open requests by due date; with {@code all} also the finished ones. */
    List<PrivacyRequest> find(boolean all, int offset, int limit);

    long count(boolean all);

    List<Long> findIdsInProgress(Instant createdBefore, long afterId, int limit);
}
