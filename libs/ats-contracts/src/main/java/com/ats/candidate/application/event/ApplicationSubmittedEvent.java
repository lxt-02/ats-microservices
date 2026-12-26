package com.ats.candidate.application.event;

import com.ats.shared.messaging.IntegrationEvent;

import java.time.Instant;

/**
 * A candidate applied to a job. {@code imported}: by a recruiter's CV import; only those who applied themselves on the
 * Career Site get the auto-reply (UC-01.3).
 */
public record ApplicationSubmittedEvent(
        Long applicationId,
        Long jobId,
        Long candidateId,
        boolean imported,
        Instant appliedAt
) implements IntegrationEvent {

    @Override
    public String recordKey() {
        return "application-" + applicationId;
    }
}
