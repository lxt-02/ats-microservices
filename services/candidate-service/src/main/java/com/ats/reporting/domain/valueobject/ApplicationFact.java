package com.ats.reporting.domain.valueobject;

import java.time.Instant;
import java.util.Set;

/**
 * One application as seen by the reports. {@code reachedStatuses} holds every pipeline state it has been in
 * (from the audit trail); {@code hiredAt} is when it reached HIRED, if it did.
 */
public record ApplicationFact(
        Long applicationId,
        Long jobId,
        String source,
        String utmSource,
        String utmMedium,
        String utmCampaign,
        String status,
        Instant appliedAt,
        boolean hmApproved,
        Long assignedDepartmentId,
        Set<String> reachedStatuses,
        Instant hiredAt
) {

    public ApplicationFact {
        reachedStatuses = reachedStatuses == null ? Set.of() : Set.copyOf(reachedStatuses);
    }
}
