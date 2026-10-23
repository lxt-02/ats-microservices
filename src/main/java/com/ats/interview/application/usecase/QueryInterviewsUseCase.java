package com.ats.interview.application.usecase;

import com.ats.candidate.application.contract.ApplicationDirectory;
import com.ats.interview.application.port.out.InterviewReadQuery;
import com.ats.interview.application.query.InterviewSearchQuery;
import com.ats.interview.application.response.InterviewResponse;
import com.ats.interview.application.service.InterviewAssembler;
import com.ats.interview.application.service.InterviewLoader;
import com.ats.interview.domain.aggregate.Interview;
import com.ats.interview.domain.repository.InterviewRepository;
import com.ats.job.application.contract.JobDirectory;
import com.ats.shared.security.CurrentUser;
import com.ats.shared.security.Roles;
import com.ats.shared.web.PageResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

/**
 * UC-02.13 View Interviewed Candidates (filter by result and date, sort), interview history of an application
 * (UC-03.2) and interview details. Recruiters and hiring managers see the jobs assigned to them (BRULE-01/05).
 */
@Service
public class QueryInterviewsUseCase {

    private final InterviewReadQuery readQuery;
    private final InterviewRepository interviewRepository;
    private final InterviewLoader loader;
    private final ApplicationDirectory applications;
    private final JobDirectory jobs;
    private final InterviewAssembler assembler;

    public QueryInterviewsUseCase(InterviewReadQuery readQuery, InterviewRepository interviewRepository,
                                  InterviewLoader loader, ApplicationDirectory applications, JobDirectory jobs,
                                  InterviewAssembler assembler) {
        this.readQuery = readQuery;
        this.interviewRepository = interviewRepository;
        this.loader = loader;
        this.applications = applications;
        this.jobs = jobs;
        this.assembler = assembler;
    }

    @Transactional(readOnly = true)
    public PageResponse<InterviewResponse> search(InterviewSearchQuery query, CurrentUser user) {
        Set<Long> scope = null;
        if (!user.hasRole(Roles.ADMIN)) {
            scope = jobs.findJobIdsAssignedTo(user.userId());
            if (query.jobId() != null && !scope.contains(query.jobId())) {
                throw new AccessDeniedException("You do not have access to this job");
            }
        }
        InterviewSearchQuery scoped = new InterviewSearchQuery(scope, query.jobId(), query.applicationId(),
                query.round(), query.status(), query.result(), query.from(), query.to(), query.sortKey(),
                query.ascending(), query.page(), query.size());
        if (scope != null && scope.isEmpty()) {
            return PageResponse.of(List.of(), query.page(), query.size(), 0);
        }
        PageResponse<InterviewReadQuery.InterviewRow> page = readQuery.search(scoped);
        List<InterviewResponse> items = assembler.rowsToResponses(page.items());
        return new PageResponse<>(items, page.page(), page.size(), page.totalElements(), page.totalPages());
    }

    @Transactional(readOnly = true)
    public InterviewResponse get(Long interviewId, CurrentUser user) {
        Interview interview = loader.interview(interviewId);
        applications.ensureCanView(interview.getApplicationId(), user);
        return assembler.toResponse(interview);
    }

    @Transactional(readOnly = true)
    public List<InterviewResponse> history(Long applicationId, CurrentUser user) {
        applications.ensureCanView(applicationId, user);
        return assembler.toResponses(interviewRepository.findByApplicationId(applicationId));
    }
}
