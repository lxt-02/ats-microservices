package com.ats.matching.infrastructure.persistence.repository;

import com.ats.matching.domain.repository.JobInvitationRepository;
import com.ats.matching.infrastructure.persistence.mapper.MatchingMyBatisMapper;
import com.ats.matching.infrastructure.persistence.record.JobInvitationRecord;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public class MyBatisJobInvitationRepository implements JobInvitationRepository {

    private final MatchingMyBatisMapper mapper;

    public MyBatisJobInvitationRepository(MatchingMyBatisMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public Long add(Long jobId, Long candidateId, String actor, Instant now) {
        JobInvitationRecord record = new JobInvitationRecord();
        record.setJobId(jobId);
        record.setCandidateId(candidateId);
        record.setInvitedBy(actor);
        record.setInvitedAt(now);
        mapper.insertInvitation(record);
        return record.getId();
    }

    @Override
    public Optional<Invitation> findById(Long id) {
        return Optional.ofNullable(mapper.findInvitation(id)).map(MyBatisJobInvitationRepository::toInvitation);
    }

    @Override
    public List<Invitation> findByCandidateIds(Collection<Long> candidateIds) {
        return candidateIds.isEmpty() ? List.of() : mapper.findInvitationsOf(candidateIds).stream()
                .map(MyBatisJobInvitationRepository::toInvitation).toList();
    }

    private static Invitation toInvitation(JobInvitationRecord record) {
        return new Invitation(record.getId(), record.getJobId(), record.getCandidateId(), record.getInvitedAt());
    }
}
