package com.ats.matching.infrastructure.persistence.record;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** Row of {@code match_score_requests}. */
@Getter
@Setter
@NoArgsConstructor
public class MatchScoreRequestRecord {

    private Long id;
    private Long applicationId;
    private Long candidateId;
    private Long jobId;
    private Instant createdAt;
}
