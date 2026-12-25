package com.ats.job.application.contract;

/**
 * The openings of a job (BRULE-18): hires and sent offers together never exceed {@code positions_count}. Every
 * method works in the caller's transaction, so the opening and the offer change together or not at all.
 */
public interface JobOpenings {

    /**
     * Keeps one opening for an offer that is being sent. Refused (HTTP 409) when none is free, also when several
     * offers are sent at the same moment.
     */
    void reserveOpening(Long jobId);

    /** Gives back the opening of a sent offer that was declined, withdrawn or has expired. */
    void releaseOpening(Long jobId);

    /** The reserved opening becomes a hire. The job closes when it was the last one. */
    void fillOpening(Long jobId, String actor);
}
