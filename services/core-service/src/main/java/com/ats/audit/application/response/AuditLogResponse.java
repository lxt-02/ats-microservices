package com.ats.audit.application.response;

import com.ats.shared.audit.AuditEntry.Change;

import java.time.Instant;
import java.util.List;

/** {@code userName} is null for the system, a visitor or a deleted user. */
public record AuditLogResponse(Long id, String entityType, Long entityId, String action, List<Change> changes,
                               Long userId, String userName, String ipAddress, Instant occurredAt) {
}
