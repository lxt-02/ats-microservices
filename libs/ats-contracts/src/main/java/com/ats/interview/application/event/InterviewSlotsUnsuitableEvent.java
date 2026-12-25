package com.ats.interview.application.event;

/** The candidate chose "None of these times work": the recruiter is told (UC-01.13, 3b). */
public record InterviewSlotsUnsuitableEvent(Long invitationId, Long applicationId, String round) {
}
