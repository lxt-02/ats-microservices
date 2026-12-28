package com.ats.auth.application.contract;

import java.time.Instant;

/**
 * An email with a one-time link that identity-service asks notification-service to send. Never an event, so that no
 * token is stored in the broker (SRS 5.3.2). {@code type}: PASSWORD_RESET or EMAIL_VERIFICATION.
 */
public record AccountEmail(String type, String email, String fullName, String linkToken, Instant expiresAt) {
}
