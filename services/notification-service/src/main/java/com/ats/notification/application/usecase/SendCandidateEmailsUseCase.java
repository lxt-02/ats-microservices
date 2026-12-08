package com.ats.notification.application.usecase;

import com.ats.candidate.application.contract.ApplicationDirectory;
import com.ats.candidate.application.contract.ApplicationInfo;
import com.ats.interview.application.contract.InterviewDirectory;
import com.ats.interview.application.contract.InterviewInfo;
import com.ats.notification.application.command.DecisionEmailCommand;
import com.ats.notification.application.response.BatchEmailResponse;
import com.ats.notification.application.service.EmailBatchWorker;
import com.ats.notification.application.service.EmailComposer;
import com.ats.notification.application.service.EmailDispatcher;
import com.ats.notification.application.service.EmailRequest;
import com.ats.notification.domain.enums.EmailType;
import com.ats.notification.domain.repository.EmailLogRepository;
import com.ats.shared.exception.ApplicationException;
import com.ats.shared.security.CurrentUser;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * UC-02.14 Send Interview Result to Candidate and UC-02.17 Send Automated Decisions, in batches. Emails are
 * recorded at once and sent in the background; candidates the recruiter does not manage (BRULE-01) or that do not
 * fit the action are listed as skipped.
 */
@Service
public class SendCandidateEmailsUseCase {

    private static final int MAX_BATCH = 200;
    private static final Set<String> CLOSED = Set.of("REJECTED", "TRANSFERRED", "HIRED", "OFFER_DECLINED");

    private final ApplicationDirectory applications;
    private final InterviewDirectory interviews;
    private final EmailComposer composer;
    private final EmailDispatcher dispatcher;
    private final EmailBatchWorker worker;
    private final EmailLogRepository logRepository;

    public SendCandidateEmailsUseCase(ApplicationDirectory applications, InterviewDirectory interviews,
                                      EmailComposer composer, EmailDispatcher dispatcher, EmailBatchWorker worker,
                                      EmailLogRepository logRepository) {
        this.applications = applications;
        this.interviews = interviews;
        this.composer = composer;
        this.dispatcher = dispatcher;
        this.worker = worker;
        this.logRepository = logRepository;
    }

    /** UC-02.14: Pass/Fail of completed Technical Interviews. */
    public BatchEmailResponse sendInterviewResults(List<Long> interviewIds, CurrentUser user) {
        List<EmailDispatcher.Queued> queued = new ArrayList<>();
        List<BatchEmailResponse.Skipped> skipped = new ArrayList<>();
        for (Long interviewId : distinct(interviewIds)) {
            Optional<InterviewInfo> interview = interviews.findById(interviewId);
            if (interview.isEmpty()) {
                skipped.add(new BatchEmailResponse.Skipped(interviewId, "Interview not found"));
                continue;
            }
            Optional<ApplicationInfo> application = manageable(interview.get().applicationId(), user);
            if (application.isEmpty()) {
                skipped.add(new BatchEmailResponse.Skipped(interviewId, "Not one of your candidates"));
                continue;
            }
            if (!"TECHNICAL".equals(interview.get().round()) || interview.get().result() == null) {
                skipped.add(new BatchEmailResponse.Skipped(interviewId, "No technical interview result yet"));
                continue;
            }
            queued.add(dispatcher.queue(composer.interviewResult(application.get(), interview.get(), user.actor())));
        }
        worker.deliverAll(queued);
        return new BatchEmailResponse(queued.size(), skipped);
    }

    /** UC-02.17: rejection letters (rejected candidates not yet notified) or progression updates. */
    public BatchEmailResponse sendDecisions(DecisionEmailCommand command, CurrentUser user) {
        boolean rejection = "REJECTION".equals(command.decision());
        if (!rejection && !"PROGRESSION".equals(command.decision())) {
            throw new IllegalArgumentException("Decision must be REJECTION or PROGRESSION");
        }
        List<EmailDispatcher.Queued> queued = new ArrayList<>();
        List<BatchEmailResponse.Skipped> skipped = new ArrayList<>();
        for (Long applicationId : distinct(command.applicationIds())) {
            Optional<ApplicationInfo> application = manageable(applicationId, user);
            if (application.isEmpty()) {
                skipped.add(new BatchEmailResponse.Skipped(applicationId, "Not one of your candidates"));
                continue;
            }
            String status = application.get().status();
            EmailRequest request;
            if (rejection) {
                if (!"REJECTED".equals(status)) {
                    skipped.add(new BatchEmailResponse.Skipped(applicationId, "Candidate is not rejected"));
                    continue;
                }
                if (logRepository.existsActive(EmailType.REJECTION, applicationId)) {
                    skipped.add(new BatchEmailResponse.Skipped(applicationId, "Rejection letter already sent"));
                    continue;
                }
                request = composer.rejection(application.get(), null, user.actor());
            } else {
                if (CLOSED.contains(status)) {
                    skipped.add(new BatchEmailResponse.Skipped(applicationId, "Application is closed"));
                    continue;
                }
                request = composer.progression(application.get(), command.message(), user.actor());
            }
            queued.add(dispatcher.queue(request));
        }
        worker.deliverAll(queued);
        return new BatchEmailResponse(queued.size(), skipped);
    }

    private Optional<ApplicationInfo> manageable(Long applicationId, CurrentUser user) {
        try {
            return Optional.of(applications.ensureCanManage(applicationId, user));
        } catch (AccessDeniedException | ApplicationException ex) {
            return Optional.empty();
        }
    }

    private static List<Long> distinct(List<Long> ids) {
        if (ids == null || ids.isEmpty() || ids.size() > MAX_BATCH) {
            throw new IllegalArgumentException("Choose between 1 and " + MAX_BATCH + " items");
        }
        return new ArrayList<>(new LinkedHashSet<>(ids));
    }
}
