package com.ats.offer.application.service;

import com.ats.candidate.application.contract.ApplicationDirectory;
import com.ats.candidate.application.contract.ApplicationInfo;
import com.ats.job.application.contract.JobDirectory;
import com.ats.job.application.contract.JobInfo;
import com.ats.job.application.contract.JobSalary;
import com.ats.offer.application.response.OfferResponse;
import com.ats.offer.domain.aggregate.Offer;
import com.ats.offer.domain.aggregate.OfferApproval;
import com.ats.offer.domain.valueobject.OfferTerms;
import com.ats.organization.application.contract.DepartmentDirectory;
import org.springframework.stereotype.Component;

import java.util.Set;

/** Adds the candidate, job and team to an offer. */
@Component
public class OfferAssembler {

    private final ApplicationDirectory applications;
    private final JobDirectory jobs;
    private final DepartmentDirectory departments;

    public OfferAssembler(ApplicationDirectory applications, JobDirectory jobs, DepartmentDirectory departments) {
        this.applications = applications;
        this.jobs = jobs;
        this.departments = departments;
    }

    public OfferResponse toResponse(Offer offer) {
        OfferTerms terms = offer.getTerms();
        return new OfferResponse(offer.getId(), offer.getApplicationId(), offer.getJobId(),
                jobTitle(offer.getJobId()), candidateName(offer.getApplicationId()), team(offer.getApplicationId()),
                offer.getVersionNo(), offer.getStatus(), terms.baseSalary(), terms.currency(), terms.startDate(),
                terms.validityDays(), terms.candidateNotes(), terms.internalNotes(), jobSalary(offer.getJobId()),
                offer.getApprovals().stream().map(OfferAssembler::toResponse).toList(), offer.getSentAt(),
                offer.getExpiresAt(), offer.getClosedAt(), offer.getCloseReason(), offer.getCreatedAt(),
                offer.getUpdatedAt(), offer.getVersion());
    }

    public String jobTitle(Long jobId) {
        return jobs.findById(jobId).map(JobInfo::title).orElse(null);
    }

    public String candidateName(Long applicationId) {
        return applications.findById(applicationId).map(ApplicationInfo::candidateName).orElse(null);
    }

    /** The team chosen by the hiring manager (UC-03.3). */
    public OfferResponse.Team team(Long applicationId) {
        return applications.findAssignedTeam(applicationId)
                .map(id -> new OfferResponse.Team(id, departments.findNames(Set.of(id)).get(id))).orElse(null);
    }

    public OfferResponse.SalaryRange jobSalary(Long jobId) {
        JobSalary salary = jobs.findSalary(jobId).orElseThrow();
        return new OfferResponse.SalaryRange(salary.min(), salary.max(), salary.currency());
    }

    private static OfferResponse.Approval toResponse(OfferApproval step) {
        return new OfferResponse.Approval(step.getSubmission(), step.getLevel(), step.getRole(),
                step.getApproverName(), step.getReason(), step.getRequestedAt(),
                step.getApproved() == null ? null : step.getApproved() ? "APPROVED" : "REJECTED", step.getComment(),
                step.getDecidedAt());
    }
}
