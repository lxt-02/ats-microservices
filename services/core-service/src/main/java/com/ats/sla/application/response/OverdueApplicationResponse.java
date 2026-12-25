package com.ats.sla.application.response;

import com.ats.sla.domain.enums.AlertLevel;
import com.ats.sla.domain.enums.SlaRole;

import java.time.Instant;

/**
 * A row of the Overdue worklist. {@code minutesLeft} is in business hours and negative once the limit has passed;
 * {@code lastAlert} is null until the first alert.
 */
public record OverdueApplicationResponse(
        Long applicationId,
        String applicationCode,
        Long candidateId,
        String candidateName,
        Long jobId,
        String jobTitle,
        String stage,
        String stageName,
        SlaRole ownerRole,
        String ownerName,
        Instant enteredAt,
        Instant dueAt,
        boolean overdue,
        long minutesLeft,
        AlertLevel lastAlert
) {
}
