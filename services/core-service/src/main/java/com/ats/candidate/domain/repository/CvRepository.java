package com.ats.candidate.domain.repository;

import com.ats.candidate.domain.aggregate.Cv;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface CvRepository {

    Cv save(Cv cv);

    /** CVs waiting to be parsed since before {@code since}, oldest first. */
    List<Long> findPendingIds(Instant since, int limit);

    Optional<Cv> findById(Long id);

    /** Newest first. */
    List<Cv> findByCandidateId(Long candidateId);
}
