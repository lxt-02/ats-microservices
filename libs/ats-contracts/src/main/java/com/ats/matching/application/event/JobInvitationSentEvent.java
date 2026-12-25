package com.ats.matching.application.event;

/** A recruiter invited a past candidate to apply (UC-02.23). */
public record JobInvitationSentEvent(Long invitationId) {
}
