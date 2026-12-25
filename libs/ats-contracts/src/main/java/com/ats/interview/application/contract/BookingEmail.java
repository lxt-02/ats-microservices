package com.ats.interview.application.contract;

import java.time.Instant;

/** What the booking invitation email needs, including a new link. Only given over the internal API. */
public record BookingEmail(Long invitationId, Long applicationId, String recipientEmail, String recipientName,
                           String linkToken, String jobTitle, String round, Instant expiresAt) {
}
