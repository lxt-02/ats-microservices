package com.ats.candidate.application.service;

import com.ats.candidate.application.contract.MatchingProfiles;
import com.ats.candidate.application.port.out.CandidateReadQuery;
import com.ats.candidate.application.port.out.MatchingReadQuery;
import com.ats.candidate.application.port.out.MatchingReadQuery.Row;
import com.ats.candidate.domain.aggregate.JobApplication;
import com.ats.candidate.domain.enums.ApplicationStatus;
import com.ats.candidate.domain.enums.CvParseStatus;
import com.ats.candidate.domain.repository.CandidateRepository;
import com.ats.shared.security.CurrentUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Service
public class MatchingProfilesService implements MatchingProfiles {

    private static final int BATCH = 1000;

    private final MatchingReadQuery matchingReadQuery;
    private final CandidateReadQuery candidateReadQuery;
    private final CandidateRepository candidateRepository;
    private final CandidateAccessPolicy accessPolicy;
    private final CandidateClock clock;

    public MatchingProfilesService(MatchingReadQuery matchingReadQuery, CandidateReadQuery candidateReadQuery,
                                   CandidateRepository candidateRepository, CandidateAccessPolicy accessPolicy,
                                   CandidateClock clock) {
        this.matchingReadQuery = matchingReadQuery;
        this.candidateReadQuery = candidateReadQuery;
        this.candidateRepository = candidateRepository;
        this.accessPolicy = accessPolicy;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ApplicationProfile> findByApplicationIds(Collection<Long> applicationIds) {
        if (applicationIds.isEmpty()) {
            return List.of();
        }
        List<Row> rows = matchingReadQuery.findByApplicationIds(applicationIds);
        Map<Long, Set<Long>> skills = skillsOf(rows);
        return rows.stream().map(row -> new ApplicationProfile(row.applicationId(),
                JobApplication.code(row.applicationId(), row.appliedAt(), clock.zone()), row.candidateId(),
                row.candidateName(), row.status(), !ApplicationStatus.valueOf(row.status()).isTerminal(),
                row.appliedAt(), CvParseStatus.PENDING.name().equals(row.cvParseStatus()),
                skills.getOrDefault(row.candidateId(), Set.of()), row.experienceMonths())).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<PastCandidate> findPastCandidates(Long jobId, Set<Long> skillIds, Collection<Long> candidateIds,
                                                  CurrentUser user) {
        if (skillIds.isEmpty() || (candidateIds != null && candidateIds.isEmpty())) {
            return List.of();
        }
        List<Row> rows = matchingReadQuery.findPastCandidates(jobId, skillIds, candidateIds,
                accessPolicy.visibilityFor(user));
        Map<Long, Set<Long>> skills = skillsOf(rows);
        return rows.stream().map(row -> new PastCandidate(row.candidateId(), row.candidateName(),
                skills.getOrDefault(row.candidateId(), Set.of()), row.experienceMonths())).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Contact> findContact(Long candidateId) {
        return candidateRepository.findById(candidateId)
                .map(candidate -> new Contact(candidate.getFullName(), candidate.getEmail()));
    }

    private Map<Long, Set<Long>> skillsOf(List<Row> rows) {
        List<Long> ids = rows.stream().map(Row::candidateId).distinct().toList();
        Map<Long, Set<Long>> skills = new HashMap<>();
        for (int from = 0; from < ids.size(); from += BATCH) {
            skills.putAll(candidateReadQuery.findSkillIdsByCandidateIds(
                    ids.subList(from, Math.min(from + BATCH, ids.size()))));
        }
        return skills;
    }
}
