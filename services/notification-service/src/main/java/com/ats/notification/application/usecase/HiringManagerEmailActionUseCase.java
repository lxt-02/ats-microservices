package com.ats.notification.application.usecase;

import com.ats.candidate.application.contract.ApplicationDirectory;
import com.ats.candidate.application.contract.ApplicationInfo;
import com.ats.job.application.contract.JobDirectory;
import com.ats.job.application.contract.JobInfo;
import com.ats.notification.application.response.HmActionResponse;
import com.ats.notification.application.service.EmailComposer;
import com.ats.notification.application.service.EmailDispatcher;
import com.ats.notification.application.service.NotificationSettings;
import com.ats.notification.domain.aggregate.ActionableEmailToken;
import com.ats.notification.domain.exception.NotificationRuleViolation;
import com.ats.notification.domain.repository.ActionableEmailTokenRepository;
import com.ats.shared.exception.ResourceNotFoundException;
import com.ats.shared.security.CurrentUser;
import com.ats.shared.security.SecureTokens;
import com.ats.user.application.contract.UserAccountContract;
import com.ats.user.application.response.UserResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.Set;

/**
 * UC-03.1 Receive Actionable Profile: the recruiter shares a candidate with the job's hiring manager, who can
 * approve the candidate for interview or reject them straight from the email (one-time link, no login).
 */
@Service
public class HiringManagerEmailActionUseCase {

    private static final int TOKEN_BYTES = 32;
    /** Stages at which the HM can still act from email (before the hiring decision of UC-03.3/03.4). */
    private static final Set<String> ACTIONABLE = Set.of("NEW", "CV_SCREENING", "CV_PASSED", "TECHNICAL_INTERVIEW",
            "TECH_PASSED");
    /** Stages of {@link #ACTIONABLE} at which the pipeline allows a rejection (BRULE-12). */
    private static final Set<String> REJECTABLE = Set.of("CV_SCREENING", "TECHNICAL_INTERVIEW");
    private static final int MAX_COMMENT = 2000;

    private final ApplicationDirectory applications;
    private final JobDirectory jobs;
    private final UserAccountContract users;
    private final ActionableEmailTokenRepository tokenRepository;
    private final EmailComposer composer;
    private final EmailDispatcher dispatcher;
    private final NotificationSettings settings;
    private final Clock clock;

    public HiringManagerEmailActionUseCase(ApplicationDirectory applications, JobDirectory jobs,
                                           UserAccountContract users, ActionableEmailTokenRepository tokenRepository,
                                           EmailComposer composer, EmailDispatcher dispatcher,
                                           NotificationSettings settings, Clock clock) {
        this.applications = applications;
        this.jobs = jobs;
        this.users = users;
        this.tokenRepository = tokenRepository;
        this.composer = composer;
        this.dispatcher = dispatcher;
        this.settings = settings;
        this.clock = clock;
    }

    /** The recruiter of the job (or an admin) sends the profile. Returns the email log id. */
    public Long share(Long applicationId, String message, CurrentUser user) {
        ApplicationInfo application = applications.ensureCanManage(applicationId, user);
        if (!ACTIONABLE.contains(application.status())) {
            throw NotificationRuleViolation.actionNotPossible(application.status());
        }
        UserResponse manager = hiringManager(application.jobId());
        String rawToken = SecureTokens.randomUrlSafe(TOKEN_BYTES);
        Instant now = clock.instant();
        ActionableEmailToken token = tokenRepository.save(ActionableEmailToken.issue(SecureTokens.sha256Hex(rawToken),
                applicationId, manager.id(), settings.getActionLinkTtl(), now));
        String cleanMessage = message == null || message.isBlank() ? null
                : message.trim().substring(0, Math.min(message.trim().length(), MAX_COMMENT));
        return dispatcher.send(composer.profileShare(application, manager.fullName(), manager.email(), rawToken,
                token.getExpiresAt(), cleanMessage, user.actor()));
    }

    @Transactional(readOnly = true)
    public HmActionResponse view(String rawToken) {
        ActionableEmailToken token = token(rawToken);
        ApplicationInfo application = applications.findById(token.getApplicationId())
                .orElseThrow(NotificationRuleViolation::actionLinkInvalid);
        String jobTitle = jobs.findById(application.jobId()).map(JobInfo::title).orElse(null);
        return new HmActionResponse(application.id(), application.code(), application.candidateName(), jobTitle,
                application.stageName(), application.skills(), application.experience(), token.getExpiresAt(),
                token.isUsable(clock.instant()) && ACTIONABLE.contains(application.status()), token.getDecision());
    }

    /**
     * APPROVE adds an evaluation note "approved for interview"; REJECT (comment required) rejects the candidate for
     * this job only (BRULE-05), which sends the rejection letter.
     */
    @Transactional
    public HmActionResponse decide(String rawToken, String decision, String comment) {
        ActionableEmailToken token = token(rawToken);
        Instant now = clock.instant();
        if (!token.isUsable(now)) {
            throw NotificationRuleViolation.actionLinkInvalid();
        }
        ApplicationInfo application = applications.findById(token.getApplicationId())
                .orElseThrow(NotificationRuleViolation::actionLinkInvalid);
        JobInfo job = jobs.findById(application.jobId()).orElseThrow(NotificationRuleViolation::actionLinkInvalid);
        UserResponse manager = users.findById(token.getHiringManagerId())
                .filter(user -> UserAccountContract.ACTIVE_STATUS.equals(user.status()))
                .orElseThrow(NotificationRuleViolation::actionLinkInvalid);
        if (!Objects.equals(job.hiringManagerId(), manager.id())) {
            throw NotificationRuleViolation.actionLinkInvalid();
        }
        if (!ACTIONABLE.contains(application.status())) {
            throw NotificationRuleViolation.actionNotPossible(application.status());
        }
        String cleanComment = comment == null || comment.isBlank() ? null : comment.trim();
        if (cleanComment != null && cleanComment.length() > MAX_COMMENT) {
            throw new IllegalArgumentException("Comment must be at most " + MAX_COMMENT + " characters");
        }
        boolean approve = "APPROVE".equals(decision);
        if (!approve && !"REJECT".equals(decision)) {
            throw new IllegalArgumentException("Decision must be APPROVE or REJECT");
        }
        if (!approve && cleanComment == null) {
            throw new IllegalArgumentException("A comment is required to reject the candidate");
        }
        if (!approve && !REJECTABLE.contains(application.status())) {
            throw NotificationRuleViolation.rejectionNotPossible(application.status());
        }
        token.use(decision, now);
        tokenRepository.save(token);
        String actor = String.valueOf(manager.id());
        // first what can be refused: core-service has a transaction of its own
        if (!approve) {
            applications.moveTo(application.id(), "REJECTED", cleanComment, actor);
        }
        applications.addNote(application.id(), manager.id(), (approve ? "Approved for interview" : "Rejected")
                + " by the hiring manager from email" + (cleanComment == null ? "." : ": " + cleanComment));
        return view(rawToken);
    }

    private ActionableEmailToken token(String rawToken) {
        if (rawToken == null || rawToken.isBlank() || rawToken.length() > 200) {
            throw new ResourceNotFoundException("Link not found");
        }
        return tokenRepository.findByHash(SecureTokens.sha256Hex(rawToken))
                .orElseThrow(() -> new ResourceNotFoundException("Link not found"));
    }

    private UserResponse hiringManager(Long jobId) {
        JobInfo job = jobs.findById(jobId).orElseThrow(() -> new ResourceNotFoundException("Job not found: " + jobId));
        if (job.hiringManagerId() == null) {
            throw NotificationRuleViolation.noHiringManager();
        }
        return users.findById(job.hiringManagerId())
                .filter(user -> UserAccountContract.ACTIVE_STATUS.equals(user.status()))
                .orElseThrow(NotificationRuleViolation::noHiringManager);
    }
}
