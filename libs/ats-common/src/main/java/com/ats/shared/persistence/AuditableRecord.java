package com.ats.shared.persistence;

import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

/**
 * Record of a table with the audit columns {@code created_at, updated_at, created_by, updated_by}.
 * {@code createdBy} / {@code updatedBy} hold the actor ({@code CurrentUser.actor()}, i.e. the user id as text).
 */
@Getter
@Setter
public abstract class AuditableRecord extends BaseRecord {

    private Instant createdAt;
    private Instant updatedAt;
    private String createdBy;
    private String updatedBy;
}
