package com.ats.matching.application.usecase;

import com.ats.candidate.application.contract.MatchingProfiles;
import com.ats.candidate.application.contract.MatchingProfiles.ApplicationProfile;
import com.ats.job.application.contract.JobDirectory;
import com.ats.job.application.contract.JobRequirements;
import com.ats.matching.domain.repository.MatchScoreRepository;
import com.ats.matching.domain.repository.MatchScoreRepository.Request;
import com.ats.matching.domain.repository.MatchScoreRepository.Target;
import com.ats.matching.domain.valueobject.MatchScore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Function 26 Calculate Match Score. The scores are locked before the skills and requirements are read, so of two runs
 * at the same time the last one always has the latest values. An application whose CV is still being parsed waits for
 * the event that follows. Closed applications keep the score they had.
 */
@Service
public class CalculateMatchScoresUseCase {

    private static final Logger log = LoggerFactory.getLogger(CalculateMatchScoresUseCase.class);
    /** Younger requests are being handled right after their commit. */
    private static final Duration LEFT_BEHIND = Duration.ofMinutes(1);
    private static final int BATCH = 100;

    private final MatchScoreRepository scores;
    private final MatchingProfiles profiles;
    private final JobDirectory jobs;
    private final TransactionTemplate transaction;
    private final Clock clock;

    public CalculateMatchScoresUseCase(MatchScoreRepository scores, MatchingProfiles profiles, JobDirectory jobs,
                                       PlatformTransactionManager transactions, Clock clock) {
        this.scores = scores;
        this.profiles = profiles;
        this.jobs = jobs;
        this.transaction = new TransactionTemplate(transactions);
        this.clock = clock;
    }

    /** Never throws: a request that failed stays and is repeated by {@link #executeLeftBehind}. */
    public void execute(Long requestId) {
        try {
            scores.findRequest(requestId).ifPresent(this::calculate);
        } catch (RuntimeException ex) {
            log.error("Match score request {} failed", requestId, ex);
        }
    }

    public void executeLeftBehind() {
        Instant createdBefore = clock.instant().minus(LEFT_BEHIND);
        long lastId = 0;
        List<Request> batch;
        do {
            batch = scores.findRequests(createdBefore, lastId, BATCH);
            for (Request request : batch) {
                lastId = request.id();
                execute(request.id());
            }
        } while (batch.size() == BATCH);
    }

    private void calculate(Request request) {
        Map<Long, List<Target>> byJob = scores.findTargets(request).stream()
                .collect(Collectors.groupingBy(Target::jobId));
        byJob.forEach((jobId, targets) -> {
            for (int from = 0; from < targets.size(); from += BATCH) {
                List<Target> batch = targets.subList(from, Math.min(from + BATCH, targets.size()));
                transaction.executeWithoutResult(status -> calculate(jobId, batch));
            }
        });
        scores.deleteRequest(request.id());
    }

    private void calculate(Long jobId, List<Target> targets) {
        List<Long> locked = scores.lock(targets.stream().map(Target::applicationId).toList());
        JobRequirements job = jobs.findRequirements(jobId).orElse(null);
        if (job == null) {
            return;
        }
        Map<Long, Boolean> scored = targets.stream()
                .collect(Collectors.toMap(Target::applicationId, Target::scored));
        Instant now = clock.instant();
        for (ApplicationProfile profile : profiles.findByApplicationIds(locked)) {
            if (!profile.cvPending() && (profile.open() || !scored.get(profile.applicationId()))) {
                scores.save(profile.applicationId(), MatchScore.calculate(job.requiredSkillIds(),
                        job.preferredSkillIds(), job.minExperienceYears(), profile.skillIds(),
                        profile.experienceMonths()), now);
            }
        }
    }
}
