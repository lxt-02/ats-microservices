package com.ats.candidate.application.contract;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** When the data of a candidate is no longer needed (BRULE-27). Erased candidates are never returned. */
public interface CandidateLifecycle {

    /** Every profile with this email: an imported CV can be a second one. */
    List<Long> findIdsByEmail(String email);

    /** Until the transaction ends, the candidate can neither apply again nor be changed. */
    Optional<State> lock(Long candidateId);

    /** Neither hired nor with an open application, the last one closed before this time. In the order of their id. */
    List<State> findClosed(Instant closedBefore, long afterId, int limit);

    /** Also for an erased candidate. */
    List<Long> findApplicationIds(Long candidateId);

    /** {@code lastClosedAt}: the last stage change, or the import of a CV that has no application. */
    record State(Long candidateId, String email, boolean hired, boolean open, Instant lastClosedAt) {
    }
}
