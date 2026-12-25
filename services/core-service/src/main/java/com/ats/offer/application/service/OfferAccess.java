package com.ats.offer.application.service;

import com.ats.job.application.contract.JobDirectory;
import com.ats.job.application.contract.JobInfo;
import com.ats.offer.domain.aggregate.Offer;
import com.ats.shared.exception.ResourceNotFoundException;
import com.ats.shared.security.CurrentUser;
import com.ats.shared.security.Roles;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import java.util.Objects;

/**
 * NFR-SEC-10: the salary of an offer is visible to the recruiter of the job and to its approvers only. Other
 * recruiters, other hiring managers and admins get 403.
 */
@Component
public class OfferAccess {

    private final JobDirectory jobs;

    public OfferAccess(JobDirectory jobs) {
        this.jobs = jobs;
    }

    public JobInfo ensureIsRecruiterOf(Long jobId, CurrentUser user) {
        JobInfo job = jobs.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job not found: " + jobId));
        if (!isRecruiterOf(job, user)) {
            throw denied();
        }
        return job;
    }

    public boolean isRecruiterOf(Long jobId, CurrentUser user) {
        return jobs.findById(jobId).filter(job -> isRecruiterOf(job, user)).isPresent();
    }

    public static boolean isApproverOf(Offer offer, CurrentUser user) {
        return offer.getApprovals().stream()
                .anyMatch(step -> Objects.equals(step.getApproverUserId(), user.userId()));
    }

    public void ensureCanView(Offer offer, CurrentUser user) {
        if (!isApproverOf(offer, user) && !isRecruiterOf(offer.getJobId(), user)) {
            throw denied();
        }
    }

    public static AccessDeniedException denied() {
        return new AccessDeniedException("You do not have access to this offer");
    }

    private static boolean isRecruiterOf(JobInfo job, CurrentUser user) {
        return user.hasRole(Roles.RECRUITER) && Objects.equals(job.recruiterId(), user.userId());
    }
}
