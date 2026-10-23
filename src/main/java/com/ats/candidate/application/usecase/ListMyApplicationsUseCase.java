package com.ats.candidate.application.usecase;

import com.ats.candidate.application.port.out.CandidateReadQuery;
import com.ats.candidate.application.response.MyApplicationResponse;
import com.ats.candidate.application.service.CandidateClock;
import com.ats.candidate.domain.aggregate.JobApplication;
import com.ats.candidate.domain.exception.CandidateRuleViolation;
import com.ats.candidate.domain.repository.CandidateRepository;
import com.ats.job.application.contract.JobDirectory;
import com.ats.job.application.contract.JobInfo;
import com.ats.shared.exception.ResourceNotFoundException;
import com.ats.shared.security.CurrentUser;
import com.ats.user.application.contract.UserAccountContract;
import com.ats.user.application.response.UserResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Candidate portal: the signed-in candidate's own applications (NFR-SEC-04), matched by their verified email
 * address — the address used on the Career Site application form.
 */
@Service
public class ListMyApplicationsUseCase {

    private final UserAccountContract users;
    private final CandidateRepository candidateRepository;
    private final CandidateReadQuery readQuery;
    private final JobDirectory jobs;
    private final CandidateClock clock;

    public ListMyApplicationsUseCase(UserAccountContract users, CandidateRepository candidateRepository,
                                     CandidateReadQuery readQuery, JobDirectory jobs, CandidateClock clock) {
        this.users = users;
        this.candidateRepository = candidateRepository;
        this.readQuery = readQuery;
        this.jobs = jobs;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<MyApplicationResponse> execute(CurrentUser currentUser) {
        UserResponse user = users.findById(currentUser.userId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        if (!user.emailVerified()) {
            throw CandidateRuleViolation.emailNotVerified();
        }
        return candidateRepository.findByEmail(user.email().trim().toLowerCase(Locale.ROOT))
                .map(candidate -> {
                    List<CandidateReadQuery.ApplicationRow> rows =
                            readQuery.findApplicationsByCandidateId(candidate.getId());
                    Map<Long, JobInfo> jobInfos = jobs.findByIds(rows.stream()
                            .map(CandidateReadQuery.ApplicationRow::jobId).toList());
                    return rows.stream().map(row -> new MyApplicationResponse(row.id(),
                            JobApplication.code(row.id(), row.appliedAt(), clock.zone()), row.jobId(),
                            jobInfos.containsKey(row.jobId()) ? jobInfos.get(row.jobId()).title() : null,
                            row.appliedAt(), MyApplicationResponse.candidateStatus(row.status()))).toList();
                })
                .orElse(List.of());
    }
}
