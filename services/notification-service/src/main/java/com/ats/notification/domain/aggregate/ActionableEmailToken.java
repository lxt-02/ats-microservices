package com.ats.notification.domain.aggregate;

import com.ats.notification.domain.exception.NotificationRuleViolation;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/**
 * One-time link in an actionable email (UC-03.1): lets the hiring manager approve or reject a candidate from the
 * inbox without logging in. Only the SHA-256 hash of the token is stored.
 */
public class ActionableEmailToken {

    private final Long id;
    private final String tokenHash;
    private final Long applicationId;
    private final Long hiringManagerId;
    private final Instant expiresAt;
    private Instant usedAt;
    private String decision;
    private final Instant createdAt;

    private ActionableEmailToken(Long id, String tokenHash, Long applicationId, Long hiringManagerId,
                                 Instant expiresAt, Instant usedAt, String decision, Instant createdAt) {
        this.id = id;
        this.tokenHash = Objects.requireNonNull(tokenHash);
        this.applicationId = Objects.requireNonNull(applicationId);
        this.hiringManagerId = Objects.requireNonNull(hiringManagerId);
        this.expiresAt = expiresAt;
        this.usedAt = usedAt;
        this.decision = decision;
        this.createdAt = createdAt;
    }

    public static ActionableEmailToken issue(String tokenHash, Long applicationId, Long hiringManagerId,
                                             Duration ttl, Instant now) {
        return new ActionableEmailToken(null, tokenHash, applicationId, hiringManagerId, now.plus(ttl), null, null,
                now);
    }

    public static ActionableEmailToken restore(Long id, String tokenHash, Long applicationId, Long hiringManagerId,
                                               Instant expiresAt, Instant usedAt, String decision,
                                               Instant createdAt) {
        return new ActionableEmailToken(id, tokenHash, applicationId, hiringManagerId, expiresAt, usedAt, decision,
                createdAt);
    }

    public boolean isUsable(Instant now) {
        return usedAt == null && now.isBefore(expiresAt);
    }

    public void use(String chosenDecision, Instant now) {
        if (!isUsable(now)) {
            throw NotificationRuleViolation.actionLinkInvalid();
        }
        usedAt = now;
        decision = chosenDecision;
    }

    public Long getId() { return id; }
    public String getTokenHash() { return tokenHash; }
    public Long getApplicationId() { return applicationId; }
    public Long getHiringManagerId() { return hiringManagerId; }
    public Instant getExpiresAt() { return expiresAt; }
    public Instant getUsedAt() { return usedAt; }
    public String getDecision() { return decision; }
    public Instant getCreatedAt() { return createdAt; }
}
