package com.ats.interview.application.service;

import com.ats.interview.domain.aggregate.InterviewTemplate;
import com.ats.interview.domain.exception.InterviewRuleViolation;
import com.ats.interview.domain.repository.InterviewTemplateRepository;
import com.ats.job.application.contract.JobDirectory;
import com.ats.job.application.contract.JobInfo;
import com.ats.shared.exception.ResourceNotFoundException;
import com.ats.shared.security.Roles;
import com.ats.user.application.contract.UserAccountContract;
import com.ats.user.application.response.UserResponse;
import org.springframework.stereotype.Component;

/** What an interview needs besides its time: the Interview Notes template and the hiring manager. */
@Component
public class InterviewSetup {

    private final InterviewLoader loader;
    private final InterviewTemplateRepository templateRepository;
    private final JobDirectory jobs;
    private final UserAccountContract users;

    public InterviewSetup(InterviewLoader loader, InterviewTemplateRepository templateRepository, JobDirectory jobs,
                          UserAccountContract users) {
        this.loader = loader;
        this.templateRepository = templateRepository;
        this.jobs = jobs;
        this.users = users;
    }

    /** The requested template, or the newest active one. */
    public Long template(Long requested) {
        if (requested != null) {
            InterviewTemplate template = loader.template(requested);
            if (!template.isActive()) {
                throw InterviewRuleViolation.noActiveTemplate();
            }
            return template.getId();
        }
        return templateRepository.findAll(true).stream().findFirst()
                .map(InterviewTemplate::getId)
                .orElseThrow(InterviewRuleViolation::noActiveTemplate);
    }

    /** The requested hiring manager, or the one of the job. */
    public UserResponse hiringManager(Long requested, Long jobId) {
        Long managerId = requested;
        if (managerId == null) {
            JobInfo job = jobs.findById(jobId)
                    .orElseThrow(() -> new ResourceNotFoundException("Job not found: " + jobId));
            managerId = job.hiringManagerId();
        }
        if (managerId == null) {
            throw InterviewRuleViolation.invalidHiringManager();
        }
        UserResponse manager = users.findById(managerId).orElseThrow(InterviewRuleViolation::invalidHiringManager);
        if (!Roles.HIRING_MANAGER.equals(manager.role())
                || !UserAccountContract.ACTIVE_STATUS.equals(manager.status())) {
            throw InterviewRuleViolation.invalidHiringManager();
        }
        return manager;
    }
}
