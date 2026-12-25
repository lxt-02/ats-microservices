package com.ats.notification.application.listener;

import com.ats.candidate.application.contract.ApplicationInfo;
import com.ats.candidate.application.event.ApplicationStatusChangedEvent;
import com.ats.candidate.application.event.ApplicationSubmittedEvent;
import com.ats.interview.application.contract.InterviewDirectory;
import com.ats.interview.application.event.InterviewCancelledEvent;
import com.ats.interview.application.event.InterviewScheduledEvent;
import com.ats.notification.application.service.EmailComposer;
import com.ats.notification.application.service.EmailDispatcher;
import com.ats.notification.application.service.NotificationSettings;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Sends the automatic emails after the change is committed, in the background (BRULE-15: auto-reply within 60s):
 * auto-reply (UC-01.3), rejection letter (UC-01.5), interview invitations (UC-01.4, UC-02.11, UC-02.15) and
 * cancellations.
 */
@Component
public class NotificationEventListener {

    private static final Logger log = LoggerFactory.getLogger(NotificationEventListener.class);
    private static final String SYSTEM = "notification";

    private final EmailComposer composer;
    private final EmailDispatcher dispatcher;
    private final InterviewDirectory interviews;
    private final NotificationSettings settings;

    public NotificationEventListener(EmailComposer composer, EmailDispatcher dispatcher, InterviewDirectory interviews,
                                     NotificationSettings settings) {
        this.composer = composer;
        this.dispatcher = dispatcher;
        this.interviews = interviews;
        this.settings = settings;
    }

    @Async
    @TransactionalEventListener(fallbackExecution = true)
    public void on(ApplicationSubmittedEvent event) {
        safely("auto-reply", () -> composer.application(event.applicationId())
                .ifPresent(application -> dispatcher.send(composer.autoReply(application, SYSTEM))));
    }

    @Async
    @TransactionalEventListener(fallbackExecution = true)
    public void on(ApplicationStatusChangedEvent event) {
        if (!"REJECTED".equals(event.toStatus()) || !event.candidateInformed()
                || !settings.isAutoRejectionLetter()) {
            return;
        }
        safely("rejection letter", () -> composer.application(event.applicationId())
                .ifPresent(application -> dispatcher.send(composer.rejection(application, null,
                        event.changedBy()))));
    }

    @Async
    @TransactionalEventListener(fallbackExecution = true)
    public void on(InterviewScheduledEvent event) {
        safely("interview invitation", () -> interviews.findById(event.interviewId()).ifPresent(interview -> {
            ApplicationInfo application = composer.application(interview.applicationId()).orElseThrow();
            composer.invitations(application, interview, event.rescheduled(), SYSTEM).forEach(dispatcher::send);
        }));
    }

    @Async
    @TransactionalEventListener(fallbackExecution = true)
    public void on(InterviewCancelledEvent event) {
        safely("interview cancellation", () -> interviews.findById(event.interviewId()).ifPresent(interview -> {
            ApplicationInfo application = composer.application(interview.applicationId()).orElseThrow();
            composer.cancellations(application, interview, event.reason(), event.byRecruiter(), SYSTEM)
                    .forEach(dispatcher::send);
        }));
    }

    private static void safely(String what, Runnable action) {
        try {
            action.run();
        } catch (RuntimeException ex) {
            log.error("Could not prepare the {} email", what, ex);
        }
    }
}
