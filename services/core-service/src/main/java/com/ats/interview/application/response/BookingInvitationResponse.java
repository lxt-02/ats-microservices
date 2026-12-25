package com.ats.interview.application.response;

import java.time.Instant;

/** {@code state}: WAITING, UNSUITABLE (no time works for the candidate), BOOKED or EXPIRED. */
public record BookingInvitationResponse(Long id, Long applicationId, String candidateName, String round, String state,
                                        Instant expiresAt, Long interviewId, boolean rescheduled, Instant invitedAt) {
}
