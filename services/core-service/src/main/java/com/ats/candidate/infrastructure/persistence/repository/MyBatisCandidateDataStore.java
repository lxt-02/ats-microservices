package com.ats.candidate.infrastructure.persistence.repository;

import com.ats.candidate.application.port.out.CandidateDataStore;
import com.ats.candidate.infrastructure.persistence.mapper.CandidateDataMapper;
import com.ats.candidate.infrastructure.persistence.view.CandidateStateView;
import com.ats.candidate.infrastructure.persistence.view.FileKeyView;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Repository
public class MyBatisCandidateDataStore implements CandidateDataStore {

    private final CandidateDataMapper mapper;

    public MyBatisCandidateDataStore(CandidateDataMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public List<Long> findIdsByEmail(String email) {
        return mapper.findIdsByEmail(email.trim().toLowerCase(Locale.ROOT));
    }

    @Override
    public Optional<State> lock(Long candidateId) {
        return Optional.ofNullable(mapper.lock(candidateId)).map(mapper::findState)
                .map(MyBatisCandidateDataStore::toState);
    }

    @Override
    public List<State> findClosed(Instant closedBefore, long afterId, int limit) {
        return mapper.findClosed(closedBefore, afterId, limit).stream().map(MyBatisCandidateDataStore::toState)
                .toList();
    }

    @Override
    public List<Long> findApplicationIds(Long candidateId) {
        return mapper.findApplicationIds(candidateId);
    }

    @Override
    public void anonymise(Long candidateId, Instant now) {
        mapper.eraseCandidate(candidateId, now);
        mapper.eraseSkills(candidateId);
        mapper.eraseCvs(candidateId, now);
        mapper.eraseApplications(candidateId);
        mapper.eraseTransitionNotes(candidateId);
        mapper.eraseNotes(candidateId);
    }

    @Override
    public Map<Long, String> findFilesToDelete(Long candidateId) {
        return mapper.findFilesToDelete(candidateId).stream()
                .collect(Collectors.toMap(FileKeyView::getId, FileKeyView::getFileKey));
    }

    @Override
    public void forgetFile(Long cvId) {
        mapper.forgetFile(cvId);
    }

    private static State toState(CandidateStateView view) {
        return new State(view.getCandidateId(), view.getEmail(), view.getHiredCount() > 0, view.getOpenCount() > 0,
                view.getLastClosedAt());
    }
}
