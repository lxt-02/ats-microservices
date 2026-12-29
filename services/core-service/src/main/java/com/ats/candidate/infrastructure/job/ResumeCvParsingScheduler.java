package com.ats.candidate.infrastructure.job;

import com.ats.candidate.application.service.CandidateClock;
import com.ats.candidate.application.service.CvParsingTrigger;
import com.ats.candidate.domain.repository.CvRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;

/**
 * CVs are parsed in memory right after the upload, so a restart loses the queue, and a full queue refuses them. This
 * job picks up CVs that have been PENDING for a while. Parsing a CV twice is harmless: only a PENDING one is parsed.
 */
@Component
public class ResumeCvParsingScheduler {

    private static final Logger log = LoggerFactory.getLogger(ResumeCvParsingScheduler.class);
    private static final Duration WAITING_TOO_LONG = Duration.ofMinutes(5);
    private static final int BATCH = 50;

    private final CvRepository cvRepository;
    private final CvParsingTrigger parsing;
    private final CandidateClock clock;

    public ResumeCvParsingScheduler(CvRepository cvRepository, CvParsingTrigger parsing, CandidateClock clock) {
        this.cvRepository = cvRepository;
        this.parsing = parsing;
        this.clock = clock;
    }

    @Scheduled(cron = "${ats.cvs.resume-parsing-cron:30 */5 * * * *}")
    public void resume() {
        List<Long> waiting = cvRepository.findPendingIds(clock.now().minus(WAITING_TOO_LONG), BATCH);
        if (!waiting.isEmpty()) {
            log.info("Resuming the parsing of {} CV(s)", waiting.size());
            waiting.forEach(parsing::parseInBackground);
        }
    }
}
