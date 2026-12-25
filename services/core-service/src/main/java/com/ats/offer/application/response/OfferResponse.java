package com.ats.offer.application.response;

import com.ats.offer.domain.enums.ApproverRole;
import com.ats.offer.domain.enums.OfferCurrency;
import com.ats.offer.domain.enums.OfferStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** For the recruiter of the job and the approvers only (NFR-SEC-10). */
public record OfferResponse(
        Long id,
        Long applicationId,
        Long jobId,
        String jobTitle,
        String candidateName,
        Team team,
        int versionNo,
        OfferStatus status,
        BigDecimal baseSalary,
        OfferCurrency currency,
        LocalDate startDate,
        Integer validityDays,
        String candidateNotes,
        String internalNotes,
        SalaryRange jobSalary,
        List<Approval> approvals,
        Instant sentAt,
        Instant expiresAt,
        Instant closedAt,
        String closeReason,
        Instant createdAt,
        Instant updatedAt,
        int version
) {

    public record Team(Long id, String name) {
    }

    public record SalaryRange(BigDecimal min, BigDecimal max, String currency) {
    }

    /** {@code decision} is null until decided. Steps of an earlier submission have a lower {@code submission}. */
    public record Approval(int submission, int level, ApproverRole role, String approver, String reason,
                           Instant requestedAt, String decision, String comment, Instant decidedAt) {
    }
}
