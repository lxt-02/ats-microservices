package com.ats.candidate.application.port.out;

import com.ats.candidate.application.query.CandidateVisibility;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Set;

public interface MatchingReadQuery {

    List<Row> findByApplicationIds(Collection<Long> applicationIds);

    /** Rows without the application fields. */
    List<Row> findPastCandidates(Long jobId, Set<Long> skillIds, Collection<Long> candidateIds,
                                 CandidateVisibility visibility);

    record Row(Long applicationId, Long candidateId, String candidateName, String status, Instant appliedAt,
               String cvParseStatus, Integer experienceMonths) {
    }
}
