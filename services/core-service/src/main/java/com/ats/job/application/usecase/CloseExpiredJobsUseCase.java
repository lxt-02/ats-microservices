package com.ats.job.application.usecase;

import com.ats.job.application.service.BusinessClock;
import com.ats.job.domain.aggregate.Job;
import com.ats.job.domain.repository.JobRepository;
import com.ats.shared.exception.ConflictException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDateTime;

/** BRULE-10: published jobs are closed at the end of their deadline date. Returns how many were closed. */
@Service
public class CloseExpiredJobsUseCase {

    private static final Logger log = LoggerFactory.getLogger(CloseExpiredJobsUseCase.class);
    private static final String SYSTEM_ACTOR = "system";

    private final JobRepository jobRepository;
    private final BusinessClock clock;

    public CloseExpiredJobsUseCase(JobRepository jobRepository, BusinessClock clock) {
        this.jobRepository = jobRepository;
        this.clock = clock;
    }

    @Transactional
    public int execute() {
        LocalDateTime businessNow = clock.localNow();
        Instant now = clock.now();
        int closed = 0;
        for (Job job : jobRepository.findPublishedWithDeadlineOnOrBefore(businessNow.toLocalDate())) {
            if (job.closeIfExpired(businessNow, SYSTEM_ACTOR, now)) {
                try {
                    jobRepository.save(job);
                    closed++;
                } catch (ConflictException ex) {
                    // Changed by a user at the same moment: the next run closes it if it is still published
                    log.info("Job {} was changed while being closed, skipped", job.getId());
                }
            }
        }
        return closed;
    }
}
