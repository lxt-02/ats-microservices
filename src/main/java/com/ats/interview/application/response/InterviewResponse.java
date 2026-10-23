package com.ats.interview.application.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record InterviewResponse(
        Long id,
        Long applicationId,
        String applicationCode,
        Long jobId,
        String jobTitle,
        Long candidateId,
        String candidateName,
        String candidateEmail,
        String round,
        String status,
        Instant scheduledAt,
        int durationMinutes,
        String location,
        Interviewer interviewer,
        Long templateId,
        Notes notes,
        String cancelReason
) {

    /** {@code userId} is set for hiring managers only (technical interviewers have no account). */
    public record Interviewer(String name, String email, Long userId) {
    }

    /** UC-02.12 imported notes, or the hiring manager's decision for Round 3. */
    public record Notes(String interviewerName, LocalDate interviewDate, String result, BigDecimal score,
                        String comments, String fileName, Instant importedAt) {
    }
}
