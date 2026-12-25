package com.ats.offer.application.service;

import com.ats.job.application.contract.JobDirectory;
import com.ats.job.application.contract.JobInfo;
import com.ats.job.application.contract.JobSalary;
import com.ats.offer.domain.aggregate.Offer;
import com.ats.offer.domain.aggregate.OfferApproval;
import com.ats.offer.domain.aggregate.OfferPolicy;
import com.ats.offer.domain.enums.ApproverRole;
import com.ats.offer.domain.enums.OfferCurrency;
import com.ats.offer.domain.exception.OfferRuleViolation;
import com.ats.offer.domain.repository.OfferPolicyRepository;
import com.ats.offer.domain.service.ApprovalLevels;
import com.ats.offer.domain.valueobject.RequiredApproval;
import com.ats.shared.security.Roles;
import com.ats.user.application.contract.UserAccountContract;
import com.ats.user.application.response.UserResponse;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

/** Who has to approve an offer (BRULE-17). */
@Component
public class OfferApprovers {

    private final JobDirectory jobs;
    private final UserAccountContract users;
    private final OfferPolicyRepository policyRepository;

    public OfferApprovers(JobDirectory jobs, UserAccountContract users, OfferPolicyRepository policyRepository) {
        this.jobs = jobs;
        this.users = users;
        this.policyRepository = policyRepository;
    }

    public List<RequiredApproval> preview(Long jobId, BigDecimal salary, OfferCurrency currency) {
        JobSalary jobSalary = jobs.findSalary(jobId).orElseThrow();
        return ApprovalLevels.required(salary, currency, jobSalary.max(), jobSalary.currency(),
                policyRepository.load());
    }

    /** The steps of the next submission of this offer. */
    public List<OfferApproval> stepsFor(Offer offer) {
        OfferPolicy policy = policyRepository.load();
        return preview(offer.getJobId(), offer.getTerms().baseSalary(), offer.getTerms().currency()).stream()
                .map(level -> level.role() == ApproverRole.HIRING_MANAGER ? hiringManagerStep(offer, level)
                        : hrDirectorStep(offer, level, policy)).toList();
    }

    private OfferApproval hiringManagerStep(Offer offer, RequiredApproval level) {
        UserResponse manager = jobs.findById(offer.getJobId()).map(JobInfo::hiringManagerId).flatMap(users::findById)
                .filter(user -> Roles.HIRING_MANAGER.equals(user.role())
                        && UserAccountContract.ACTIVE_STATUS.equals(user.status()))
                .orElseThrow(OfferRuleViolation::noHiringManager);
        return step(offer, level, manager.id(), manager.fullName(), manager.email());
    }

    private static OfferApproval hrDirectorStep(Offer offer, RequiredApproval level, OfferPolicy policy) {
        if (policy.hrDirectorEmail() == null) {
            throw OfferRuleViolation.noHrDirector();
        }
        return step(offer, level, null, "HR Director", policy.hrDirectorEmail());
    }

    private static OfferApproval step(Offer offer, RequiredApproval level, Long userId, String name, String email) {
        return new OfferApproval(null, offer.getSubmission() + 1, level.level(), level.role(), userId, name, email,
                level.reason(), null, null, null, null, null);
    }
}
