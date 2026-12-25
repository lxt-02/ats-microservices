package com.ats.matching.application.service;

import com.ats.job.application.contract.JobDirectory;
import com.ats.job.application.contract.JobInfo;
import com.ats.matching.domain.repository.JobInvitationRepository;
import com.ats.matching.domain.repository.MatchScoreRepository;
import com.ats.privacy.application.contract.PersonalData;
import com.ats.privacy.application.contract.PersonalDataHolder;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Scores tell what a person can do, so they are deleted. That somebody was invited stays, without the person. */
@Service
@Order(4)
public class MatchingPersonalData implements PersonalDataHolder {

    private final MatchScoreRepository scores;
    private final JobInvitationRepository invitations;
    private final JobDirectory jobs;

    public MatchingPersonalData(MatchScoreRepository scores, JobInvitationRepository invitations, JobDirectory jobs) {
        this.scores = scores;
        this.invitations = invitations;
        this.jobs = jobs;
    }

    @Override
    public PersonalData export(Subject subject) {
        List<Map<String, Object>> data = invitations.findByCandidateIds(List.of(subject.candidateId())).stream()
                .map(invitation -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("job", jobs.findById(invitation.jobId()).map(JobInfo::title).orElse(null));
                    item.put("invitedAt", invitation.invitedAt());
                    return item;
                }).toList();
        return new PersonalData("invitationsToApply", data, Map.of());
    }

    @Override
    public void erase(Subject subject, Instant now) {
        scores.deleteOf(subject.candidateId());
    }

    @Override
    public boolean deleteFiles(Subject subject) {
        return true;
    }
}
