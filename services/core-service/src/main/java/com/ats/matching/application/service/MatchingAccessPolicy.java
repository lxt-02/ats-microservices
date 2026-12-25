package com.ats.matching.application.service;

import com.ats.job.application.contract.JobDirectory;
import com.ats.job.application.contract.JobInfo;
import com.ats.shared.exception.ResourceNotFoundException;
import com.ats.shared.security.CurrentUser;
import com.ats.shared.security.Roles;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import java.util.Objects;

/** BRULE-01: match scores and suggestions are for the recruiter of the job, or an admin. */
@Component
public class MatchingAccessPolicy {

    private final JobDirectory jobs;

    public MatchingAccessPolicy(JobDirectory jobs) {
        this.jobs = jobs;
    }

    public JobInfo ensureIsRecruiterOf(Long jobId, CurrentUser user) {
        JobInfo job = jobs.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job not found: " + jobId));
        if (!user.hasRole(Roles.ADMIN) && !Objects.equals(job.recruiterId(), user.userId())) {
            throw new AccessDeniedException("You do not have access to this job");
        }
        return job;
    }
}
