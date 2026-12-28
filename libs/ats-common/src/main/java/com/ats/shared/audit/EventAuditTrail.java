package com.ats.shared.audit;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.annotation.Transactional;

/** Sends the entries to core-service; reliable, because the outbox is saved with the change. */
class EventAuditTrail implements AuditTrail {

    private final ApplicationEventPublisher events;

    EventAuditTrail(ApplicationEventPublisher events) {
        this.events = events;
    }

    @Override
    @Transactional
    public void record(AuditEntry entry) {
        events.publishEvent(new AuditRecordedEvent(entry));
    }
}
