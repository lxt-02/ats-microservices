package com.ats.interview.application.event;

/**
 * An interview was scheduled or rescheduled: invitations go to the candidate and the interviewer / hiring manager
 * (UC-01.4, UC-02.11, UC-02.15). {@code round} is an InterviewRound name.
 */
public record InterviewScheduledEvent(Long interviewId, Long applicationId, String round, boolean rescheduled) {
}
