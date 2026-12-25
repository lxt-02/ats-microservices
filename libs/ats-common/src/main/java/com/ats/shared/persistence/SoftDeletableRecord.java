package com.ats.shared.persistence;

import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

/**
 * Auditable record that is never physically deleted: {@code is_deleted} / {@code deleted_at}.
 * Queries must filter {@code is_deleted = FALSE}; MyBatis maps {@code is_deleted} to {@code deleted} in the
 * mapper's resultMap.
 */
@Getter
@Setter
public abstract class SoftDeletableRecord extends AuditableRecord {

    private boolean deleted;
    private Instant deletedAt;
}
