package com.ats.shared.persistence;

import lombok.Getter;
import lombok.Setter;

/**
 * Base of every persistence record (a row of a table, mapped by MyBatis): the generated primary key.
 * Records live in {@code infrastructure/persistence/record} and are converted to/from domain aggregates by a
 * {@code *PersistenceConverter}; the domain layer never sees them.
 */
@Getter
@Setter
public abstract class BaseRecord {

    /** {@code id BIGINT GENERATED ... AS IDENTITY}; filled by MyBatis after insert ({@code useGeneratedKeys}). */
    private Long id;
}
