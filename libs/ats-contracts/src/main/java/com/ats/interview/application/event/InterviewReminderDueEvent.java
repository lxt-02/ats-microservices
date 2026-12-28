package com.ats.interview.application.event;

import com.ats.shared.messaging.IntegrationEvent;

/** The candidate and the interviewer are reminded, {@code hoursBefore} (24 or 2) hours before the start. */
public record InterviewReminderDueEvent(Long interviewId, Long applicationId, int hoursBefore) implements IntegrationEvent {

    @Override
    public String recordKey() {
        return "application-" + applicationId;
    }
}
