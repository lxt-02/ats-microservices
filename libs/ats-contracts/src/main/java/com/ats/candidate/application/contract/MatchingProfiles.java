package com.ats.candidate.application.contract;

import com.ats.shared.security.CurrentUser;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * What candidates are compared by: skills and experience only (BRULE-23). Names are for the screen. Erased candidates
 * are never returned.
 */
public interface MatchingProfiles {

    List<ApplicationProfile> findByApplicationIds(Collection<Long> applicationIds);

    /**
     * Candidates the user may see (BRULE-01) who have at least one of these skills and an email address, did not
     * apply to this job and were never hired. {@code candidateIds} narrows the search when it is not null.
     */
    List<PastCandidate> findPastCandidates(Long jobId, Set<Long> skillIds, Collection<Long> candidateIds,
                                           CurrentUser user);

    Optional<Contact> findContact(Long candidateId);

    /** {@code cvPending}: the CV is still being parsed. {@code status} is an ApplicationStatus name. */
    record ApplicationProfile(Long applicationId, String applicationCode, Long candidateId, String candidateName,
                              String status, boolean open, Instant appliedAt, boolean cvPending, Set<Long> skillIds,
                              Integer experienceMonths) {
    }

    record PastCandidate(Long candidateId, String candidateName, Set<Long> skillIds, Integer experienceMonths) {
    }

    record Contact(String name, String email) {
    }
}
