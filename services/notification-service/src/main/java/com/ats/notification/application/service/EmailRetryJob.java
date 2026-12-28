package com.ats.notification.application.service;

import com.ats.notification.application.port.out.EmailContents;
import com.ats.notification.domain.aggregate.EmailLog;
import com.ats.notification.domain.enums.EmailType;
import com.ats.notification.domain.repository.EmailLogRepository;
import com.ats.privacy.application.event.PrivacyRequestFinishedEvent;
import com.ats.shared.messaging.EventConsumer;
import com.ats.shared.messaging.EventMessage;
import com.ats.shared.web.CorrelationId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.time.Clock;
import java.util.List;
import java.util.Optional;

/** Sends what is due: failed emails whose retry time has come (BRULE-15) and emails left by a restart. */
@Component
public class EmailRetryJob {

    private static final Logger log = LoggerFactory.getLogger(EmailRetryJob.class);
    private static final int BATCH = 50;

    private final EmailLogRepository logRepository;
    private final EmailDispatcher dispatcher;
    private final EventConsumer events;
    private final NotificationPlanner planner;
    private final EmailContents contents;
    private final ObjectMapper json;
    private final Clock clock;

    public EmailRetryJob(EmailLogRepository logRepository, EmailDispatcher dispatcher, EventConsumer events,
                         NotificationPlanner planner, EmailContents contents, ObjectMapper json, Clock clock) {
        this.logRepository = logRepository;
        this.dispatcher = dispatcher;
        this.events = events;
        this.planner = planner;
        this.contents = contents;
        this.json = json;
        this.clock = clock;
    }

    @Scheduled(cron = "${ats.notification.retry-cron:0 * * * * *}")
    public void run() {
        List<EmailLog> due;
        do {
            due = logRepository.findDue(clock.instant(), BATCH);
            due.forEach(this::send);
        } while (due.size() == BATCH);
        logRepository.findSentWithContent(EmailType.PRIVACY_ANSWER, BATCH).forEach(this::forgetAnswer);
    }

    private void send(EmailLog entry) {
        if (entry.getEventId() == null) {
            if (entry.getType().isSensitive()) {
                dispatcher.redeliver(entry, () -> {
                    throw new IllegalStateException("The link of this email is not stored, please ask for a new one");
                });
            } else {
                dispatcher.deliver(new EmailDispatcher.Queued(entry, entry.getBodyHtml()));
            }
            return;
        }
        Optional<EventMessage> event = events.find(entry.getEventId());
        CorrelationId.run(event.map(EventMessage::correlationId).orElse(null), () -> dispatcher.redeliver(entry,
                () -> planner.plan(event.orElseThrow(
                                () -> new IllegalStateException("The event of this email is no longer stored")))
                        .emails().stream().filter(email -> email.type() == entry.getType()
                                && entry.getRecipient().equalsIgnoreCase(email.recipient())).findFirst()));
    }

    /** SRS 3.11.2: once the last email of a request is sent, no service keeps the address of the candidate. */
    private void forgetAnswer(EmailLog entry) {
        try {
            Optional<EventMessage> event = events.find(entry.getEventId());
            event.ifPresent(message -> contents.privacyAnswerSent(json.treeToValue(message.data(),
                    PrivacyRequestFinishedEvent.class).requestId()));
            logRepository.removeContent(entry.getId());
        } catch (RuntimeException ex) {
            log.warn("The address of answered privacy request email {} is removed later: {}", entry.getId(),
                    ex.getMessage());
        }
    }
}
