package com.ats.job.domain.repository;

import com.ats.job.domain.aggregate.Job;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** Persists a job together with its required skills. Finders ignore soft-deleted jobs. */
public interface JobRepository {

    /**
     * Refused with a ConflictException when somebody else saved the job after this copy was loaded.
     * The hires and reservations are not written here, see {@link #reserveOpening} and {@link #fillOpening}.
     */
    Job save(Job job);

    /** Reserves an opening if one is free, in one atomic update; false when all are filled or reserved. */
    boolean reserveOpening(Long id);

    /** False when nothing is reserved. */
    boolean releaseOpening(Long id);

    /** Turns a reservation into a hire, in one atomic update; false when nothing is reserved. */
    boolean fillOpening(Long id);

    Optional<Job> findById(Long id);

    List<Job> findByIds(Collection<Long> ids);

    /** Published jobs whose deadline is on or before {@code date}. */
    List<Job> findPublishedWithDeadlineOnOrBefore(LocalDate date);
}
