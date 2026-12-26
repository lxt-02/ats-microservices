package com.ats.interview.application.event;

import com.ats.shared.messaging.IntegrationEvent;

/**
 * An interview was cancelled. {@code byRecruiter} is false when the system cancelled it because the application
 * left the stage (rejected, transferred): the candidate then gets the rejection letter instead.
 */
public record InterviewCancelledEvent(Long interviewId, Long applicationId, String round,
                                      boolean byRecruiter) implements IntegrationEvent {

    @Override
    public String recordKey() {
        return "application-" + applicationId;
    }
}
