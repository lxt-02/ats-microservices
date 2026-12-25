package com.ats.matching.infrastructure.persistence.record;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** Row of {@code match_scores}. */
@Getter
@Setter
@NoArgsConstructor
public class MatchScoreRecord {

    private Long applicationId;
    private Long jobId;
    private String breakdown;
    private Integer formulaVersion;
    private Instant calculatedAt;
}
