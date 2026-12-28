package com.ats.audit.application.listener;

import com.ats.shared.audit.AuditEntry;
import com.ats.shared.audit.AuditRecordedEvent;
import com.ats.shared.audit.AuditTrail;
import com.ats.shared.messaging.EventHandler;
import com.ats.shared.messaging.EventMessage;
import com.ats.shared.messaging.IntegrationEvent;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.util.Set;

/** Entries of identity-service and notification-service. */
@Component
class AuditEventHandler implements EventHandler {

    private final AuditTrail trail;
    private final ObjectMapper json;

    AuditEventHandler(AuditTrail trail, ObjectMapper json) {
        this.trail = trail;
        this.json = json;
    }

    @Override
    public Set<String> types() {
        return Set.of(IntegrationEvent.typeOf(AuditRecordedEvent.class));
    }

    @Override
    public Runnable prepare(EventMessage event) {
        AuditEntry entry = json.treeToValue(event.data(), AuditRecordedEvent.class).entry();
        return () -> trail.record(entry);
    }
}
