package com.ats.shared.audit;

import java.time.Instant;
import java.util.List;

/**
 * One change. Without a user it was made by the system, or by a visitor without an account.
 *
 * @param entityId null when a request was refused
 */
public record AuditEntry(String entityType, Long entityId, Action action, List<Change> changes, Long userId,
                         String ipAddress, Instant occurredAt) {

    public enum Action {
        CREATE, UPDATE, DELETE,
        /** NFR-SEC-05: a request that needs another role or another person. */
        ACCESS_DENIED
    }

    /** Values as text; null means empty, {@link AuditInterceptor#HIDDEN} that it is personal data. */
    public record Change(String field, String oldValue, String newValue) {
    }
}
