package com.ats.interview.application.event;

import com.ats.shared.messaging.IntegrationEvent;

/** The candidate chose "None of these times work": the recruiter is told (UC-01.13, 3b). */
public record InterviewSlotsUnsuitableEvent(Long invitationId, Long applicationId, String round) implements IntegrationEvent {

    @Override
    public String recordKey() {
        return "application-" + applicationId;
    }
}
