package com.ats.auth.infrastructure.persistence.record;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** Row of table {@code login_lockouts}. */
@Getter
@Setter
@NoArgsConstructor
public class LoginLockoutRecord {

    private Long userId;
    private Integer failedAttempts;
    private Instant lockedUntil;
    private Instant lastFailedAt;
}
