package com.ats.notification.application.usecase;

import com.ats.candidate.application.contract.ApplicationDirectory;
import com.ats.notification.application.port.out.EmailLogReadQuery;
import com.ats.notification.application.query.EmailLogSearchQuery;
import com.ats.notification.application.response.EmailLogResponse;
import com.ats.notification.application.service.EmailBatchWorker;
import com.ats.notification.application.service.EmailDispatcher;
import com.ats.notification.domain.aggregate.EmailLog;
import com.ats.notification.domain.enums.EmailStatus;
import com.ats.notification.domain.exception.NotificationRuleViolation;
import com.ats.notification.domain.repository.EmailLogRepository;
import com.ats.shared.exception.ResourceNotFoundException;
import com.ats.shared.security.CurrentUser;
import com.ats.shared.security.Roles;
import com.ats.shared.web.PageResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.util.List;

/**
 * Email communication history (non-UI function 20, BRULE-07). Admins see everything and can send failed emails
 * again; recruiters and hiring managers see the emails of an application of their jobs.
 */
@Service
public class EmailLogUseCase {

    private final EmailLogReadQuery readQuery;
    private final EmailLogRepository repository;
    private final ApplicationDirectory applications;
    private final EmailBatchWorker worker;
    private final Clock clock;

    public EmailLogUseCase(EmailLogReadQuery readQuery, EmailLogRepository repository,
                           ApplicationDirectory applications, EmailBatchWorker worker, Clock clock) {
        this.readQuery = readQuery;
        this.repository = repository;
        this.applications = applications;
        this.worker = worker;
        this.clock = clock;
    }

    public PageResponse<EmailLogResponse> search(EmailLogSearchQuery query, CurrentUser user) {
        if (!user.hasRole(Roles.ADMIN)) {
            if (query.applicationId() == null) {
                throw new AccessDeniedException("Choose an application to see its emails");
            }
            applications.ensureCanView(query.applicationId(), user);
        }
        return readQuery.search(query);
    }

    public EmailLogResponse get(Long id) {
        return toResponse(load(id), true);
    }

    public EmailLogResponse retry(Long id) {
        EmailLog log = load(id);
        if (log.getStatus() != EmailStatus.FAILED || !log.canBeSentAgain()) {
            throw NotificationRuleViolation.notRetryable();
        }
        log.requeue(clock.instant());
        EmailLog saved = repository.save(log);
        // an email of an event is prepared anew by EmailRetryJob within a minute
        if (saved.getEventId() == null) {
            worker.deliverAll(List.of(new EmailDispatcher.Queued(saved, saved.getBodyHtml())));
        }
        return toResponse(saved, false);
    }

    private EmailLog load(Long id) {
        return repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Email not found: " + id));
    }

    static EmailLogResponse toResponse(EmailLog log, boolean withBody) {
        return new EmailLogResponse(log.getId(), log.getType().name(), log.getTemplateVersion(), log.getRecipient(),
                log.getSubject(), withBody ? log.getBodyHtml() : null, log.getApplicationId(), log.getInterviewId(),
                log.getStatus().name(), log.getAttempts(), log.getLastError(), log.getNextAttemptAt(),
                log.getSentAt(), log.getCreatedAt());
    }
}
