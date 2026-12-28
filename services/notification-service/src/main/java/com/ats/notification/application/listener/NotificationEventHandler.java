package com.ats.notification.application.listener;

import com.ats.notification.application.service.EmailBatchWorker;
import com.ats.notification.application.service.EmailDispatcher;
import com.ats.notification.application.service.EmailRequest;
import com.ats.notification.application.service.NotificationPlan;
import com.ats.notification.application.service.NotificationPlanner;
import com.ats.notification.domain.enums.EmailType;
import com.ats.notification.domain.repository.EmailLogRepository;
import com.ats.notification.domain.repository.UserNotificationRepository;
import com.ats.shared.messaging.EventHandler;
import com.ats.shared.messaging.EventMessage;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.List;
import java.util.Set;

/**
 * Records the emails and notifications of an event together with the event itself, so each is made once (BRULE-30).
 * The emails go out after that; {@link com.ats.notification.application.service.EmailRetryJob} sends what is left.
 */
@Component
public class NotificationEventHandler implements EventHandler {

    private final NotificationPlanner planner;
    private final EmailDispatcher dispatcher;
    private final EmailBatchWorker worker;
    private final EmailLogRepository logRepository;
    private final UserNotificationRepository notifications;

    public NotificationEventHandler(NotificationPlanner planner, EmailDispatcher dispatcher, EmailBatchWorker worker,
                                    EmailLogRepository logRepository, UserNotificationRepository notifications) {
        this.planner = planner;
        this.dispatcher = dispatcher;
        this.worker = worker;
        this.logRepository = logRepository;
        this.notifications = notifications;
    }

    @Override
    public Set<String> types() {
        return planner.types();
    }

    @Override
    public Runnable prepare(EventMessage event) {
        NotificationPlan plan = planner.plan(event);
        return () -> {
            List<EmailDispatcher.Queued> emails = plan.emails().stream().filter(this::isNew).map(dispatcher::queue)
                    .toList();
            plan.notifications().forEach(notifications::save);
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    worker.deliverAll(emails);
                }
            });
        };
    }

    /** The recruiter may already have sent the rejection letter by hand (UC-02.17). */
    private boolean isNew(EmailRequest email) {
        return email.type() != EmailType.REJECTION
                || !logRepository.existsActive(EmailType.REJECTION, email.applicationId());
    }
}
