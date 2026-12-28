package com.ats.interview.application.event;

import com.ats.shared.messaging.IntegrationEvent;

/** The candidate is invited to choose an interview time (UC-02.21). {@code round} is an InterviewRound name. */
public record InterviewBookingInvitedEvent(Long invitationId, Long applicationId, String round) implements IntegrationEvent {

    @Override
    public String recordKey() {
        return "application-" + applicationId;
    }
}
