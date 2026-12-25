package com.ats.sla.application.service;

import com.ats.candidate.application.event.ApplicationStatusChangedEvent;
import com.ats.candidate.application.event.ApplicationSubmittedEvent;
import com.ats.candidate.application.event.CandidateTransferredEvent;
import com.ats.interview.application.contract.InterviewDirectory;
import com.ats.interview.application.contract.InterviewInfo;
import com.ats.interview.application.event.InterviewCancelledEvent;
import com.ats.interview.application.event.InterviewScheduledEvent;
import com.ats.shared.infrastructure.time.ClockConfiguration;
import com.ats.sla.domain.aggregate.StageClock;
import com.ats.sla.domain.enums.SlaStage;
import com.ats.sla.domain.repository.SlaSettingsRepository;
import com.ats.sla.domain.repository.StageClockRepository;
import com.ats.sla.domain.valueobject.SlaSettings;
import com.ats.sla.domain.valueobject.StageLimit;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/**
 * Starts, moves and stops the stage clocks inside the transaction that changed the application or the interview, so a
 * clock always matches the stage. In the interview stages the time runs from the end of the interview.
 */
@Component
@Transactional(propagation = Propagation.MANDATORY)
public class StageClockListener {

    private static final String SCHEDULED = "SCHEDULED";

    private final StageClockRepository clocks;
    private final SlaSettingsRepository settingsRepository;
    private final InterviewDirectory interviews;
    private final Clock clock;

    public StageClockListener(StageClockRepository clocks, SlaSettingsRepository settingsRepository,
                              InterviewDirectory interviews, Clock clock) {
        this.clocks = clocks;
        this.settingsRepository = settingsRepository;
        this.interviews = interviews;
        this.clock = clock;
    }

    @EventListener
    public void on(ApplicationSubmittedEvent event) {
        enter(event.applicationId(), event.jobId(), SlaStage.NEW, event.appliedAt());
    }

    @EventListener
    public void on(CandidateTransferredEvent event) {
        enter(event.targetApplicationId(), event.targetJobId(), SlaStage.NEW, event.transferredAt());
    }

    @EventListener
    public void on(ApplicationStatusChangedEvent event) {
        clocks.stop(event.applicationId(), event.changedAt());
        SlaStage.of(event.toStatus())
                .ifPresent(stage -> enter(event.applicationId(), event.jobId(), stage, event.changedAt()));
    }

    @EventListener
    public void on(InterviewScheduledEvent event) {
        restart(event.applicationId(), event.round(),
                interviewEnd(event.applicationId(), event.round(), clock.instant()));
    }

    @EventListener
    public void on(InterviewCancelledEvent event) {
        restart(event.applicationId(), event.round(), clock.instant());
    }

    private void enter(Long applicationId, Long jobId, SlaStage stage, Instant at) {
        SlaSettings settings = settingsRepository.load();
        StageLimit limit = settings.limitOf(stage);
        if (limit.enabled()) {
            Instant start = stage.interviewRound() == null ? at
                    : interviewEnd(applicationId, stage.interviewRound(), at);
            clocks.save(StageClock.start(applicationId, jobId, limit, at, start, settings.calendar(),
                    ClockConfiguration.BUSINESS_ZONE));
        }
    }

    private void restart(Long applicationId, String round, Instant start) {
        clocks.lockRunning(applicationId).filter(running -> round.equals(running.stage().interviewRound()))
                .ifPresent(running -> clocks.save(running.restart(start, settingsRepository.load().calendar(),
                        ClockConfiguration.BUSINESS_ZONE)));
    }

    /** {@code otherwise} when no interview is planned, e.g. after a reopen. */
    private Instant interviewEnd(Long applicationId, String round, Instant otherwise) {
        return interviews.findByApplicationId(applicationId).stream()
                .filter(interview -> round.equals(interview.round()) && SCHEDULED.equals(interview.status()))
                .map(StageClockListener::endOf).findFirst().orElse(otherwise);
    }

    private static Instant endOf(InterviewInfo interview) {
        return interview.scheduledAt().plus(Duration.ofMinutes(interview.durationMinutes()));
    }
}
