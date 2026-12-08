package com.ats.auth.domain.repository;

import com.ats.auth.domain.aggregate.AuthToken;
import com.ats.auth.domain.enums.AuthTokenPurpose;

import java.time.Instant;
import java.util.Optional;

public interface AuthTokenRepository {

    AuthToken save(AuthToken token);

    Optional<AuthToken> findByHash(String tokenHash);

    /** Marks the user's unused tokens of this purpose as used (a new link replaces the old ones). */
    int invalidateOpen(Long userId, AuthTokenPurpose purpose, Instant now);
}
