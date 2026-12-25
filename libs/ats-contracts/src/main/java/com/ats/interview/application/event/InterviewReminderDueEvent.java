package com.ats.interview.application.event;

/** The candidate and the interviewer are reminded, {@code hoursBefore} (24 or 2) hours before the start. */
public record InterviewReminderDueEvent(Long interviewId, Long applicationId, int hoursBefore) {
}
