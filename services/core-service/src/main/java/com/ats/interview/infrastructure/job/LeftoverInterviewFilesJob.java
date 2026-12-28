package com.ats.interview.infrastructure.job;

import com.ats.interview.application.port.out.InterviewFileStorage;
import com.ats.interview.infrastructure.persistence.mapper.InterviewFileMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;

/**
 * NFR-SAFE-02: interview files are deleted when nothing refers to them, e.g. because the service stopped in the
 * middle of an upload. An upload that is refused deletes its file at once. Files of the last 12 hours are left alone,
 * so a leftover is gone within 24 hours.
 */
@Component
public class LeftoverInterviewFilesJob {

    private static final Logger log = LoggerFactory.getLogger(LeftoverInterviewFilesJob.class);
    private static final Duration MIN_AGE = Duration.ofHours(12);

    private final InterviewFileStorage storage;
    private final InterviewFileMapper mapper;
    private final Clock clock;

    public LeftoverInterviewFilesJob(InterviewFileStorage storage, InterviewFileMapper mapper, Clock clock) {
        this.storage = storage;
        this.mapper = mapper;
        this.clock = clock;
    }

    @Scheduled(cron = "${ats.files.cleanup-cron:0 40 */6 * * *}")
    public void execute() {
        long deleted = storage.findOlderThan(clock.instant().minus(MIN_AGE)).stream()
                .filter(key -> !mapper.isFileUsed(key)).filter(storage::delete).count();
        if (deleted > 0) {
            log.info("Deleted {} files that nothing refers to", deleted);
        }
    }
}
