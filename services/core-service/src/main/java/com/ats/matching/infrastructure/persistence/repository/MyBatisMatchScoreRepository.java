package com.ats.matching.infrastructure.persistence.repository;

import com.ats.matching.domain.repository.MatchScoreRepository;
import com.ats.matching.domain.valueobject.MatchScore;
import com.ats.matching.infrastructure.persistence.mapper.MatchingMyBatisMapper;
import com.ats.matching.infrastructure.persistence.record.MatchScoreRecord;
import com.ats.matching.infrastructure.persistence.record.MatchScoreRequestRecord;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** The explanation of a score is stored as JSON; the columns next to it are for sorting. */
@Repository
public class MyBatisMatchScoreRepository implements MatchScoreRepository {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final MatchingMyBatisMapper mapper;

    public MyBatisMatchScoreRepository(MatchingMyBatisMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public void add(Long applicationId, Long jobId, Long candidateId, Instant appliedAt) {
        mapper.insertScore(applicationId, jobId, candidateId, appliedAt);
    }

    @Override
    public Request request(RequestScope scope, Long id, Instant now) {
        MatchScoreRequestRecord record = new MatchScoreRequestRecord();
        switch (scope) {
            case APPLICATION -> record.setApplicationId(id);
            case CANDIDATE -> record.setCandidateId(id);
            case JOB -> record.setJobId(id);
        }
        record.setCreatedAt(now);
        mapper.insertRequest(record);
        return toRequest(record);
    }

    @Override
    public Optional<Request> findRequest(Long requestId) {
        return Optional.ofNullable(mapper.findRequest(requestId)).map(MyBatisMatchScoreRepository::toRequest);
    }

    @Override
    public List<Request> findRequests(Instant createdBefore, long afterId, int limit) {
        return mapper.findRequests(createdBefore, afterId, limit).stream()
                .map(MyBatisMatchScoreRepository::toRequest).toList();
    }

    @Override
    public void deleteRequest(Long requestId) {
        mapper.deleteRequest(requestId);
    }

    @Override
    public List<Target> findTargets(Request request) {
        Long id = request.targetId();
        return mapper.findTargets(request.scope() == RequestScope.APPLICATION ? id : null,
                        request.scope() == RequestScope.CANDIDATE ? id : null,
                        request.scope() == RequestScope.JOB ? id : null).stream()
                .map(record -> new Target(record.getApplicationId(), record.getJobId(),
                        record.getCalculatedAt() != null)).toList();
    }

    @Override
    public List<Long> lock(Collection<Long> applicationIds) {
        return mapper.lock(applicationIds);
    }

    @Override
    public void save(Long applicationId, MatchScore score, Instant now) {
        mapper.updateScore(applicationId, score.score(), score.requiredMatched(), JSON.writeValueAsString(score),
                MatchScore.FORMULA_VERSION, now);
    }

    @Override
    public List<Ranked> findRanked(Long jobId, int offset, int limit) {
        return mapper.findRanked(jobId, offset, limit).stream().map(MyBatisMatchScoreRepository::toRanked).toList();
    }

    @Override
    public long count(Long jobId) {
        return mapper.countByJob(jobId);
    }

    @Override
    public void deleteOf(Long candidateId) {
        mapper.deleteByCandidate(candidateId);
    }

    private static Ranked toRanked(MatchScoreRecord record) {
        return new Ranked(record.getApplicationId(),
                record.getBreakdown() == null ? null : JSON.readValue(record.getBreakdown(), MatchScore.class),
                record.getFormulaVersion(), record.getCalculatedAt());
    }

    private static Request toRequest(MatchScoreRequestRecord record) {
        if (record.getApplicationId() != null) {
            return new Request(record.getId(), RequestScope.APPLICATION, record.getApplicationId());
        }
        return record.getCandidateId() != null
                ? new Request(record.getId(), RequestScope.CANDIDATE, record.getCandidateId())
                : new Request(record.getId(), RequestScope.JOB, record.getJobId());
    }
}
