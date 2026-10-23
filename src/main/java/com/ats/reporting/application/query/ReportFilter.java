package com.ats.reporting.application.query;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Set;

/**
 * Applications included in a report. {@code jobIds} is the caller's scope (null = every job, admins);
 * {@code from}/{@code to} are application dates (business time zone), {@code appliedFrom}/{@code appliedBefore}
 * the same as instants.
 */
public record ReportFilter(Set<Long> jobIds, Long jobId, Long departmentId, LocalDate from, LocalDate to,
                           Instant appliedFrom, Instant appliedBefore) {
}
