package com.ats.interview.api.request;

import com.ats.interview.application.query.InterviewSearchQuery;
import com.ats.interview.domain.enums.InterviewResult;
import com.ats.interview.domain.enums.InterviewRound;
import com.ats.interview.domain.enums.InterviewStatus;
import com.ats.shared.validation.AllowedSortKeys;
import com.ats.shared.web.BasePagination;

import java.time.LocalDate;

/**
 * UC-02.13: {@code ?jobId=3&round=TECHNICAL&status=COMPLETED&result=PASS&from=2026-10-01&to=2026-10-31
 * &sort=interviewDate,desc}.
 */
public record SearchInterviewRequest(
        Long jobId,
        Long applicationId,
        InterviewRound round,
        InterviewStatus status,
        InterviewResult result,
        LocalDate from,
        LocalDate to,
        Integer page,
        Integer size,
        @AllowedSortKeys({"scheduledAt", "interviewDate", "result", "score"}) String sort
) implements BasePagination {

    public InterviewSearchQuery toQuery() {
        return new InterviewSearchQuery(null, jobId, applicationId, round == null ? null : round.name(),
                status == null ? null : status.name(), result == null ? null : result.name(), from, to, sortKey(),
                sortAscending(), pageOrDefault(), sizeOrDefault());
    }
}
