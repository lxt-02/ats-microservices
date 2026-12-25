package com.ats.privacy.application.contract;

import java.time.Instant;

/** The email with the one-time link to "My personal data". Only given over the internal API. */
public record PrivacyLinkEmail(String recipientEmail, String linkToken, Instant expiresAt) {
}
