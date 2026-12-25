package com.ats.matching.application.response;

import java.time.Instant;

/** {@code match} is null while {@code calculating}: the CV is still being parsed. */
public record RankedApplicationResponse(Long applicationId, String applicationCode, Long candidateId,
                                        String candidateName, String status, Instant appliedAt, boolean calculating,
                                        MatchExplanation match, Integer formulaVersion, Instant calculatedAt) {
}
