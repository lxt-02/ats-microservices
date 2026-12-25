package com.ats.privacy.domain.repository;

import java.time.Instant;
import java.util.Optional;

/** One-time links to "My personal data". */
public interface PrivacyLinkRepository {

    Long create(String email, Instant now, Instant expiresAt);

    boolean existsSince(String email, Instant since);

    /** Replaces the token of a link that is still valid. */
    Optional<Link> renewToken(Long id, String tokenHash, Instant now);

    Optional<Link> findValid(String tokenHash, Instant now);

    /** Uses the link up; empty when somebody was faster. */
    Optional<Link> take(String tokenHash, Instant now);

    void deleteExpired(Instant now);

    record Link(Long id, String email, Instant expiresAt) {
    }
}
