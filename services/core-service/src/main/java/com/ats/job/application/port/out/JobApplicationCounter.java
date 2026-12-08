package com.ats.job.application.port.out;

import java.util.Collection;
import java.util.Map;

/**
 * Answered by the candidate module (in-process in core-service), so the Job module can show application counts
 * and refuse to delete jobs that have applications.
 */
public interface JobApplicationCounter {

    /** Number of applications per job id; jobs without applications may be absent. */
    Map<Long, Long> countByJobIds(Collection<Long> jobIds);
}
