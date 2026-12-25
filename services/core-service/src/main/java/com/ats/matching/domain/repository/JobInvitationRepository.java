package com.ats.matching.domain.repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface JobInvitationRepository {

    /** Throws Spring's DuplicateKeyException when the candidate was invited to this job already. */
    Long add(Long jobId, Long candidateId, String actor, Instant now);

    Optional<Invitation> findById(Long id);

    List<Invitation> findByCandidateIds(Collection<Long> candidateIds);

    record Invitation(Long id, Long jobId, Long candidateId, Instant invitedAt) {
    }
}
