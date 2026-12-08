package com.ats.interview.application.port.out;

import com.ats.interview.application.query.InterviewSearchQuery;
import com.ats.shared.web.PageResponse;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public interface InterviewReadQuery {

    PageResponse<InterviewRow> search(InterviewSearchQuery query);

    record InterviewRow(
            Long id,
            Long applicationId,
            Long jobId,
            Long candidateId,
            String round,
            String status,
            Instant scheduledAt,
            Integer durationMinutes,
            String location,
            String interviewerName,
            String interviewerEmail,
            Long interviewerUserId,
            String result,
            BigDecimal score,
            String comments,
            LocalDate interviewDate,
            String notesFileName,
            Instant notesImportedAt
    ) {
    }
}
