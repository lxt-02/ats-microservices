package com.ats.auth.application.event;

import java.time.Instant;

/** UC-01.10: email the one-time reset link. {@code rawToken} is never stored. */
public record PasswordResetRequestedEvent(Long userId, String email, String fullName, String rawToken,
                                          Instant expiresAt) {
}
