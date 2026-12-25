package com.ats.interview.application.event;

/** The candidate is invited to choose an interview time (UC-02.21). {@code round} is an InterviewRound name. */
public record InterviewBookingInvitedEvent(Long invitationId, Long applicationId, String round) {
}
