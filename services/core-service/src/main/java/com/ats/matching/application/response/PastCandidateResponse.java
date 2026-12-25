package com.ats.matching.application.response;

import java.time.Instant;

/**
 * {@code invitedAt}: already invited to this job. {@code invitedElsewhereAt}: invited to another job in the last
 * 30 days, which the recruiter should be warned about.
 */
public record PastCandidateResponse(Long candidateId, String candidateName, MatchExplanation match,
                                    Instant invitedAt, Instant invitedElsewhereAt) {
}
