package com.ats.auth.domain.aggregate;

import java.time.Duration;
import java.time.Instant;

/** NFR-SEC-03: 5 consecutive failed password logins lock the account for 15 minutes. */
public class LoginLockout {

    public static final int MAX_FAILURES = 5;
    public static final Duration LOCK_DURATION = Duration.ofMinutes(15);

    private final Long userId;
    private int failedAttempts;
    private Instant lockedUntil;
    private Instant lastFailedAt;

    private LoginLockout(Long userId, int failedAttempts, Instant lockedUntil, Instant lastFailedAt) {
        this.userId = userId;
        this.failedAttempts = failedAttempts;
        this.lockedUntil = lockedUntil;
        this.lastFailedAt = lastFailedAt;
    }

    public static LoginLockout none(Long userId) {
        return new LoginLockout(userId, 0, null, null);
    }

    public static LoginLockout restore(Long userId, int failedAttempts, Instant lockedUntil, Instant lastFailedAt) {
        return new LoginLockout(userId, failedAttempts, lockedUntil, lastFailedAt);
    }

    public boolean isLocked(Instant now) {
        return lockedUntil != null && now.isBefore(lockedUntil);
    }

    /** Records a wrong password; returns true when this failure locks the account. */
    public boolean recordFailure(Instant now) {
        if (lockedUntil != null && !now.isBefore(lockedUntil)) {
            failedAttempts = 0;
            lockedUntil = null;
        }
        failedAttempts++;
        lastFailedAt = now;
        if (failedAttempts >= MAX_FAILURES) {
            lockedUntil = now.plus(LOCK_DURATION);
            failedAttempts = 0;
            return true;
        }
        return false;
    }

    public void reset() {
        failedAttempts = 0;
        lockedUntil = null;
    }

    public Long getUserId() { return userId; }
    public int getFailedAttempts() { return failedAttempts; }
    public Instant getLockedUntil() { return lockedUntil; }
    public Instant getLastFailedAt() { return lastFailedAt; }
}
