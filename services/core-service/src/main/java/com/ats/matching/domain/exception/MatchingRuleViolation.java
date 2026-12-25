package com.ats.matching.domain.exception;

import com.ats.shared.exception.RuleViolationException;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/** Preconditions of UC-02.22 and UC-02.23. */
public final class MatchingRuleViolation {

    private MatchingRuleViolation() {
    }

    /** MATCHING_R1: there is nothing to compare candidates with. */
    public static RuleViolationException noSkills() {
        return new RuleViolationException("MATCHING_R1",
                "Add at least one Required or Preferred skill to this job to see match scores.", false);
    }

    /** MATCHING_R2: only a published job can be applied to. */
    public static RuleViolationException jobNotPublished() {
        return new RuleViolationException("MATCHING_R2",
                "Past candidates can only be suggested and invited while the job is published.", false);
    }

    /** MATCHING_R3 (4a): send the request again with {@code confirmed} to invite them anyway. */
    public static RuleViolationException recentlyInvited(Collection<Long> candidateIds) {
        return new RuleViolationException("MATCHING_R3",
                "Some candidates were invited to another job in the last 30 days.", false,
                Map.of("candidateIds", List.copyOf(candidateIds)));
    }

    /** MATCHING_R4: applied, invited, hired or withdrew the consent in the meantime, or was never suggested. */
    public static RuleViolationException cannotBeInvited(Collection<Long> candidateIds) {
        return new RuleViolationException("MATCHING_R4",
                "Some candidates can no longer be invited to this job. Please refresh the list.", false,
                Map.of("candidateIds", List.copyOf(candidateIds)));
    }
}
