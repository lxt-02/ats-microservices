package com.ats.sla.application.usecase;

import com.ats.sla.application.event.SlaAlertRaisedEvent;
import com.ats.sla.application.service.SlaContacts;
import com.ats.sla.domain.aggregate.StageClock;
import com.ats.sla.domain.enums.AlertLevel;
import com.ats.sla.domain.enums.SlaRole;
import com.ats.sla.domain.repository.StageClockRepository;
import com.ats.sla.domain.valueobject.SlaAlert;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Instant;
import java.util.Set;

/**
 * Function 27: raises the alerts that are due. The clock is locked and read again first, so two instances raise an
 * alert once and an application that has just moved on gets none.
 */
@Service
public class RaiseSlaAlertsUseCase {

    private static final Logger log = LoggerFactory.getLogger(RaiseSlaAlertsUseCase.class);
    private static final int BATCH = 500;

    private final StageClockRepository clocks;
    private final SlaContacts contacts;
    private final ApplicationEventPublisher events;
    private final TransactionTemplate transaction;
    private final Clock clock;

    public RaiseSlaAlertsUseCase(StageClockRepository clocks, SlaContacts contacts, ApplicationEventPublisher events,
                                 PlatformTransactionManager transactions, Clock clock) {
        this.clocks = clocks;
        this.contacts = contacts;
        this.events = events;
        this.transaction = new TransactionTemplate(transactions);
        this.clock = clock;
    }

    public void execute() {
        for (Long id : clocks.findIdsToAlert(clock.instant(), BATCH)) {
            try {
                transaction.executeWithoutResult(status -> clocks.lockById(id).ifPresent(this::raise));
            } catch (RuntimeException ex) {
                log.error("Could not raise the alerts of stage clock {}", id, ex);
            }
        }
    }

    private void raise(StageClock stageClock) {
        Instant now = clock.instant();
        Set<AlertLevel> raised = clocks.findRaisedLevels(stageClock.id());
        for (AlertLevel level : AlertLevel.values()) {
            if (raised.contains(level) || !stageClock.isDue(level, now)) {
                continue;
            }
            SlaRole role = stageClock.recipientOf(level);
            Long userId = contacts.userId(role, stageClock.jobId());
            SlaAlert alert = clocks.addAlert(new SlaAlert(null, stageClock.id(), level, role, userId, now));
            if (userId == null && role != SlaRole.HR_DIRECTOR) {
                log.warn("Job {} has no {} to tell about application {}", stageClock.jobId(), role,
                        stageClock.applicationId());
            }
            events.publishEvent(new SlaAlertRaisedEvent(alert.id(), stageClock.applicationId(), stageClock.jobId(),
                    stageClock.stage().name(), level.name(), userId));
        }
    }
}
