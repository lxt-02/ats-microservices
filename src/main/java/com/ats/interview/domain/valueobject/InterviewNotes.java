package com.ats.interview.domain.valueobject;

import com.ats.interview.domain.enums.InterviewResult;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Data taken from a completed Interview Notes Excel file (BRULE-03). */
public record InterviewNotes(
        String interviewerName,
        LocalDate interviewDate,
        InterviewResult result,
        BigDecimal score,
        String comments
) {
}
