package com.ats.interview.application.contract;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/**
 * Read-only view of an interview for other modules. {@code round}, {@code status} and {@code result} are
 * InterviewRound / InterviewStatus / InterviewResult names; result fields are null until the notes are known.
 */
public record InterviewInfo(
        Long id,
        Long applicationId,
        Long jobId,
        Long candidateId,
        String round,
        String status,
        Instant scheduledAt,
        int durationMinutes,
        String location,
        String interviewerName,
        String interviewerEmail,
        Long interviewerUserId,
        Long templateId,
        String result,
        BigDecimal score,
        String comments,
        LocalDate interviewDate,
        String cancelReason
) {
}
