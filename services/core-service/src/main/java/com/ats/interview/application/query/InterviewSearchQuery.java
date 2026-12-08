package com.ats.interview.application.query;

import java.time.LocalDate;
import java.util.Set;

/**
 * UC-02.13 list filters. {@code jobIds} is the caller's scope (null = every job, admins); {@code from}/{@code to}
 * filter the interview date (scheduled date, or the date written in the notes).
 */
public record InterviewSearchQuery(
        Set<Long> jobIds,
        Long jobId,
        Long applicationId,
        String round,
        String status,
        String result,
        LocalDate from,
        LocalDate to,
        String sortKey,
        boolean ascending,
        int page,
        int size
) {
}
