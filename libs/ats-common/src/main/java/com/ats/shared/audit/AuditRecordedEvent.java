package com.ats.shared.audit;

import com.ats.shared.messaging.IntegrationEvent;

/** An audit entry of another service on its way to core-service. */
public record AuditRecordedEvent(AuditEntry entry) implements IntegrationEvent {

    @Override
    public String recordKey() {
        return "audit-" + entry.entityType() + "-" + entry.entityId();
    }
}
