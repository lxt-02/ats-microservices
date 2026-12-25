package com.ats.job.application.service;

import com.ats.job.application.contract.JobOpenings;
import com.ats.job.domain.aggregate.Job;
import com.ats.job.domain.exception.JobRuleViolation;
import com.ats.job.domain.repository.JobRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** BRULE-18. MANDATORY: the opening and the offer or hire are saved together or not at all. */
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
    public void reserveOpening(Long jobId) {
        if (!jobRepository.reserveOpening(jobId)) {
            throw JobRuleViolation.noFreeOpening(jobLoader.load(jobId).getDetails().positionsCount());
        }
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void releaseOpening(Long jobId) {
        if (!jobRepository.releaseOpening(jobId)) {
            throw new IllegalStateException("Job " + jobId + " has no reserved opening to release");
        }
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void fillOpening(Long jobId, String actor) {
        if (!jobRepository.fillOpening(jobId)) {
            throw new IllegalStateException("Job " + jobId + " has no reserved opening to fill");
        }
        // Loaded after the update: the row is locked by this transaction, so the counters are current
        Job job = jobLoader.load(jobId);
        if (job.closeIfFilled(actor, clock.now())) {
            jobRepository.save(job);
        }
    }
}
