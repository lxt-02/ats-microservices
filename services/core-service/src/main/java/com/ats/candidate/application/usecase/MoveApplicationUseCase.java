package com.ats.candidate.application.usecase;

import com.ats.candidate.application.command.MoveApplicationCommand;
import com.ats.candidate.application.response.ApplicationDetailResponse;
import com.ats.candidate.application.service.ApplicationWorkflow;
import com.ats.candidate.application.service.CandidateAccessPolicy;
import com.ats.candidate.application.service.CandidateClock;
import com.ats.candidate.domain.aggregate.JobApplication;
import com.ats.candidate.domain.enums.ApplicationStatus;
import com.ats.candidate.domain.exception.CandidateRuleViolation;
import com.ats.offer.application.contract.OfferOutcomes;
import com.ats.shared.security.CurrentUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

/**
 * UC-02.7 Move Candidate Stage (Kanban drag &amp; drop), UC-02.9 screening Pass/Reject and UC-02.18
 * offer outcome. The job's recruiter (or an admin) moves; BRULE-12 decides which moves exist. The
 * interview stages follow from scheduling an interview and importing its result, and the decision after the HM
 * interview is not a move either: see {@link DecideAfterHmInterviewUseCase}.
 */
@Service
public class MoveApplicationUseCase {

    private static final Set<ApplicationStatus> INTERVIEW_STAGES = Set.of(ApplicationStatus.TECHNICAL_INTERVIEW,
            ApplicationStatus.TECH_PASSED, ApplicationStatus.HM_INTERVIEW);

    private final ApplicationWorkflow workflow;
    private final CandidateAccessPolicy accessPolicy;
    private final GetApplicationDetailUseCase detail;
    private final OfferOutcomes offerOutcomes;
    private final CandidateClock clock;

    public MoveApplicationUseCase(ApplicationWorkflow workflow, CandidateAccessPolicy accessPolicy,
                                  GetApplicationDetailUseCase detail, OfferOutcomes offerOutcomes,
                                  CandidateClock clock) {
        this.workflow = workflow;
        this.accessPolicy = accessPolicy;
        this.detail = detail;
        this.offerOutcomes = offerOutcomes;
        this.clock = clock;
    }

    @Transactional
    public ApplicationDetailResponse execute(MoveApplicationCommand command, CurrentUser user) {
        JobApplication application = workflow.load(command.applicationId());
        accessPolicy.ensureCanManageJob(application.getJobId(), user);
        if (application.getStatus() == ApplicationStatus.HM_INTERVIEW
                && command.toStatus() == ApplicationStatus.REJECTED) {
            throw CandidateRuleViolation.hiringManagerDecides();
        }
        if (INTERVIEW_STAGES.contains(command.toStatus()) && application.getStatus().canMoveTo(command.toStatus())) {
            throw CandidateRuleViolation.movedByInterview(command.toStatus());
        }
        if (application.getStatus() == ApplicationStatus.OFFERED
                && command.toStatus() == ApplicationStatus.REJECTED) {
            throw CandidateRuleViolation.withdrawOfferInstead();
        }
        application.moveTo(command.toStatus(), command.note(), user.actor(), clock.now());
        if (command.toStatus() == ApplicationStatus.HIRED
                || command.toStatus() == ApplicationStatus.OFFER_DECLINED) {
            offerOutcomes.record(application.getId(), command.toStatus() == ApplicationStatus.HIRED, command.note(),
                    user.actor());
        }
        workflow.save(application);
        return detail.execute(application.getId(), user);
    }
}
