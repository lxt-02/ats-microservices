package com.ats.audit.infrastructure.persistence;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** Row of table {@code audit_logs}; {@code changes} is a JSON list. */
@Getter
@Setter
@NoArgsConstructor
public class AuditLogRecord {

    private Long id;
    private String entityType;
    private Long entityId;
    private String action;
    private String changes;
    private Long userId;
    private String ipAddress;
    private Instant occurredAt;
}
