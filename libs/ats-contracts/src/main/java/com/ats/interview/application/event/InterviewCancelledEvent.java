package com.ats.interview.application.event;

/**
 * An interview was cancelled. {@code byRecruiter} is false when the system cancelled it because the application
 * left the stage (rejected, transferred): the candidate then gets the rejection letter instead.
 */
public record InterviewCancelledEvent(Long interviewId, Long applicationId, String round, String reason,
                                      boolean byRecruiter) {
}
