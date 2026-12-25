package com.ats.interview.application.service;

import com.ats.job.application.contract.JobDirectory;
import com.ats.job.application.contract.JobInfo;
import com.ats.shared.exception.ResourceNotFoundException;
import com.ats.shared.security.CurrentUser;
import com.ats.shared.security.Roles;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import java.util.Objects;

/** BRULE-01: slots and invitations of a job belong to its recruiter; an admin may help out. */
@Component
public class JobRecruiterPolicy {

    private final JobDirectory jobs;

    public JobRecruiterPolicy(JobDirectory jobs) {
        this.jobs = jobs;
    }

    public JobInfo ensureCanManage(Long jobId, CurrentUser user) {
        JobInfo job = jobs.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job not found: " + jobId));
        if (!user.hasRole(Roles.ADMIN) && !Objects.equals(job.recruiterId(), user.userId())) {
            throw new AccessDeniedException("You do not have access to this job");
        }
        return job;
    }
}
