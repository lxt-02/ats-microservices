package com.ats.job.application.contract;

/** The openings of a job (BRULE-18): hires never exceed {@code positions_count}. */
public interface JobOpenings {

    /**
     * Takes one opening for a hired candidate, in the caller's transaction. The job closes when it was the last
     * one. Refused (HTTP 409) when no opening is free, also when several users hire at the same moment.
     */
    void fillOpening(Long jobId, String actor);
}
