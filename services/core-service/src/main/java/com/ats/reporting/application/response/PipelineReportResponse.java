package com.ats.reporting.application.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * UC-03.5 / non-UI function 17. Rates are percentages with one decimal (null when nothing to divide by).
 * {@code totalCost} in VND: the recruitment costs in the dates of the filter; {@code costPerHire} null without a hire.
 */
public record PipelineReportResponse(
        Filter filter,
        long totalApplications,
        List<FunnelStage> funnel,
        List<Conversion> conversions,
        Map<String, Long> outcomes,
        Double averageDaysToHire,
        BigDecimal totalCost,
        BigDecimal costPerHire,
        List<TeamAssignment> teamAssignments,
        Instant generatedAt
) {

    public record Filter(Long jobId, Long departmentId, LocalDate from, LocalDate to) {
    }

    public record FunnelStage(String stage, String label, long count, BigDecimal percentOfApplications) {
    }

    public record Conversion(String key, String label, long from, long to, BigDecimal rate) {
    }

    public record TeamAssignment(Long departmentId, String name, long candidates) {
    }
}
