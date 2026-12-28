package com.ats.shared.security.access;

import java.util.Optional;

/**
 * Grants of accounts, shared by all services. When the store is unavailable every method throws
 * {@link com.ats.shared.exception.ExternalServiceException}.
 */
public interface AccessGrantsCache {

    Optional<AccessGrants> find(Long userId);

    /** Changes with every {@link #evict}. Read it before loading grants and pass it to {@link #put}. */
    String version(Long userId);

    /** Stores the grants unless the account was evicted since {@code expectedVersion} was read. */
    void put(Long userId, AccessGrants grants, String expectedVersion);

    /**
     * Makes a change of the account count from its next request on. In a transaction it runs at once, so that a failure
     * rolls the change back, and again after the commit, because a request in between may have read the old data.
     */
    void evict(Long userId);
}
