package com.ats.job.application.service;

import com.ats.job.application.contract.JobOpenings;
import com.ats.job.domain.aggregate.Job;
import com.ats.job.domain.exception.JobRuleViolation;
import com.ats.job.domain.repository.JobRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** BRULE-18. MANDATORY: the opening and the hire are saved together or not at all. */
@Service
public class JobOpeningsService implements JobOpenings {

    private final JobRepository jobRepository;
    private final JobLoader jobLoader;
    private final BusinessClock clock;

    public JobOpeningsService(JobRepository jobRepository, JobLoader jobLoader, BusinessClock clock) {
        this.jobRepository = jobRepository;
        this.jobLoader = jobLoader;
        this.clock = clock;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void fillOpening(Long jobId, String actor) {
        boolean filled = jobRepository.fillOpening(jobId);
        // Loaded after the update: the row is locked by this transaction, so the counters are current
        Job job = jobLoader.load(jobId);
        if (!filled) {
            throw JobRuleViolation.noFreeOpening(job.getDetails().positionsCount());
        }
        if (job.closeIfFilled(actor, clock.now())) {
            jobRepository.save(job);
        }
    }
}
