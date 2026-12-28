package com.ats.matching.application.event;

import com.ats.shared.messaging.IntegrationEvent;

/** A recruiter invited a past candidate to apply (UC-02.23). */
public record JobInvitationSentEvent(Long invitationId) implements IntegrationEvent {

    @Override
    public String recordKey() {
        return "job-invitation-" + invitationId;
    }
}
