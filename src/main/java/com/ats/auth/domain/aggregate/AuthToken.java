package com.ats.auth.domain.aggregate;

import com.ats.auth.domain.enums.AuthTokenPurpose;
import com.ats.auth.domain.exception.AccountRuleViolation;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/** One-time token sent by email (password reset, email verification). Only its SHA-256 hash is stored. */
public class AuthToken {

    private final Long id;
    private final Long userId;
    private final AuthTokenPurpose purpose;
    private final String tokenHash;
    private final Instant expiresAt;
    private Instant usedAt;
    private final Instant createdAt;

    private AuthToken(Long id, Long userId, AuthTokenPurpose purpose, String tokenHash, Instant expiresAt,
                      Instant usedAt, Instant createdAt) {
        this.id = id;
        this.userId = Objects.requireNonNull(userId);
        this.purpose = Objects.requireNonNull(purpose);
        this.tokenHash = Objects.requireNonNull(tokenHash);
        this.expiresAt = Objects.requireNonNull(expiresAt);
        this.usedAt = usedAt;
        this.createdAt = createdAt;
    }

    public static AuthToken issue(Long userId, AuthTokenPurpose purpose, String tokenHash, Duration ttl,
                                  Instant now) {
        return new AuthToken(null, userId, purpose, tokenHash, now.plus(ttl), null, now);
    }

    public static AuthToken restore(Long id, Long userId, AuthTokenPurpose purpose, String tokenHash,
                                    Instant expiresAt, Instant usedAt, Instant createdAt) {
        return new AuthToken(id, userId, purpose, tokenHash, expiresAt, usedAt, createdAt);
    }

    /** Consumes the token; fails when it is for something else, already used or expired. */
    public void use(AuthTokenPurpose expected, Instant now) {
        if (purpose != expected || usedAt != null || !now.isBefore(expiresAt)) {
            throw AccountRuleViolation.invalidLink();
        }
        usedAt = now;
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public AuthTokenPurpose getPurpose() { return purpose; }
    public String getTokenHash() { return tokenHash; }
    public Instant getExpiresAt() { return expiresAt; }
    public Instant getUsedAt() { return usedAt; }
    public Instant getCreatedAt() { return createdAt; }
}
