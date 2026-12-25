package com.ats.offer.application.contract;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/**
 * Everything an offer email needs, including a new one-time link ({@code linkToken}). Only given over the internal
 * API at the moment of sending: events never carry the salary or a token (NFR-SEC-10, BRULE-20).
 * {@code internalNotes}, {@code jobSalaryMin/Max} and {@code approvalReason} are set for approvers only.
 */
public record OfferEmail(
        Long offerId,
        Long applicationId,
        String recipientEmail,
        String recipientName,
        String linkToken,
        String candidateName,
        String jobTitle,
        String team,
        BigDecimal baseSalary,
        String currency,
        LocalDate startDate,
        Instant expiresAt,
        String candidateNotes,
        String internalNotes,
        BigDecimal jobSalaryMin,
        BigDecimal jobSalaryMax,
        String jobCurrency,
        String approvalReason
) {
}
