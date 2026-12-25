package com.ats.matching.domain.repository;

import com.ats.matching.domain.valueobject.MatchScore;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface MatchScoreRepository {

    /** Lists a new application, without a score yet. */
    void add(Long applicationId, Long jobId, Long candidateId, Instant appliedAt);

    Request request(RequestScope scope, Long id, Instant now);

    Optional<Request> findRequest(Long requestId);

    List<Request> findRequests(Instant createdBefore, long afterId, int limit);

    void deleteRequest(Long requestId);

    /** The applications of a request, by job. */
    List<Target> findTargets(Request request);

    /** Those that still exist; nobody else calculates them until the transaction ends. In the order of their id. */
    List<Long> lock(Collection<Long> applicationIds);

    void save(Long applicationId, MatchScore score, Instant now);

    /** Best first; equal scores by matched required skills, then the earlier application. Without a score last. */
    List<Ranked> findRanked(Long jobId, int offset, int limit);

    long count(Long jobId);

    void deleteOf(Long candidateId);

    enum RequestScope {
        APPLICATION, CANDIDATE, JOB
    }

    record Request(Long id, RequestScope scope, Long targetId) {
    }

    record Target(Long applicationId, Long jobId, boolean scored) {
    }

    /** {@code score} is null while it has not been calculated. */
    record Ranked(Long applicationId, MatchScore score, Integer formulaVersion, Instant calculatedAt) {
    }
}
