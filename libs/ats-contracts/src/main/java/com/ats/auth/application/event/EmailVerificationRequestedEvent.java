package com.ats.auth.application.event;

import java.time.Instant;

/** UC-01.7: email the link that verifies the candidate's email address. {@code rawToken} is never stored. */
public record EmailVerificationRequestedEvent(Long userId, String email, String fullName, String rawToken,
                                              Instant expiresAt) {
}
