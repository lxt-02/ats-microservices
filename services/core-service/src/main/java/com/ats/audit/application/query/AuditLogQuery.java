package com.ats.audit.application.query;

import com.ats.shared.audit.AuditEntry.Action;

import java.time.Instant;

/** Every filter is optional; {@code from} is included, {@code to} is not. */
public record AuditLogQuery(String entityType, Long entityId, Action action, Long userId, Instant from, Instant to) {
}
