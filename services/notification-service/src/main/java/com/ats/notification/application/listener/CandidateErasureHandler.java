package com.ats.notification.application.listener;

import com.ats.notification.application.port.out.EmailContents;
import com.ats.notification.domain.repository.EmailLogRepository;
import com.ats.notification.domain.repository.UserNotificationRepository;
import com.ats.privacy.application.contract.ErasureOrder;
import com.ats.privacy.application.event.CandidateErasureConfirmedEvent;
import com.ats.privacy.application.event.CandidateErasureRequestedEvent;
import com.ats.shared.messaging.EventHandler;
import com.ats.shared.messaging.EventMessage;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.util.Optional;
import java.util.Set;

/**
 * BRULE-28 in this service: emails keep only their type, time and status, notifications that name the candidate are
 * deleted, then core-service is told.
 */
@Component
public class CandidateErasureHandler implements EventHandler {

    private static final String SERVICE = "NOTIFICATION";

    private final EmailContents contents;
    private final EmailLogRepository logRepository;
    private final UserNotificationRepository notifications;
    private final ApplicationEventPublisher events;
    private final ObjectMapper json;

    public CandidateErasureHandler(EmailContents contents, EmailLogRepository logRepository,
                                   UserNotificationRepository notifications, ApplicationEventPublisher events,
                                   ObjectMapper json) {
        this.contents = contents;
        this.logRepository = logRepository;
        this.notifications = notifications;
        this.events = events;
        this.json = json;
    }

    @Override
    public Set<String> types() {
        return Set.of("CandidateErasureRequested");
    }

    @Override
    public Runnable prepare(EventMessage event) {
        CandidateErasureRequestedEvent request =
                json.treeToValue(event.data(), CandidateErasureRequestedEvent.class);
        Optional<ErasureOrder> order = request.pendingServices().contains(SERVICE)
                ? contents.erasure(request.requestId()) : Optional.empty();
        return () -> order.ifPresent(found -> {
            logRepository.erase(found.applicationIds(), found.email());
            notifications.deleteByApplications(found.applicationIds());
            events.publishEvent(new CandidateErasureConfirmedEvent(request.requestId(), SERVICE));
        });
    }
}
