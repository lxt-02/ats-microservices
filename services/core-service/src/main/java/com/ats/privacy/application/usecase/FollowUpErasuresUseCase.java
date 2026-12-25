package com.ats.privacy.application.usecase;

import com.ats.privacy.application.event.PrivacyRequestDelayedEvent;
import com.ats.privacy.application.service.Erasures;
import com.ats.privacy.domain.aggregate.PrivacyRequest;
import com.ats.privacy.domain.enums.RequestStatus;
import com.ats.privacy.domain.repository.PrivacyLinkRepository;
import com.ats.privacy.domain.repository.PrivacyRequestRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * Asks services that have not confirmed an erasure again, e.g. because they were stopped, and tells the admins once
 * when that takes longer than 24 hours (UC-01.14, 5b).
 */
@Service
public class FollowUpErasuresUseCase {

    private static final Logger log = LoggerFactory.getLogger(FollowUpErasuresUseCase.class);
    private static final Duration FIRST_REPEAT = Duration.ofMinutes(10);
    private static final Duration ALERT_AFTER = Duration.ofHours(24);
    private static final int BATCH = 200;

    private final PrivacyRequestRepository requestRepository;
    private final PrivacyLinkRepository linkRepository;
    private final Erasures erasures;
    private final ApplicationEventPublisher events;
    private final TransactionTemplate transaction;
    private final Clock clock;

    public FollowUpErasuresUseCase(PrivacyRequestRepository requestRepository, PrivacyLinkRepository linkRepository,
                                   Erasures erasures, ApplicationEventPublisher events,
                                   PlatformTransactionManager transactions, Clock clock) {
        this.requestRepository = requestRepository;
        this.linkRepository = linkRepository;
        this.erasures = erasures;
        this.events = events;
        this.transaction = new TransactionTemplate(transactions);
        this.clock = clock;
    }

    public void execute() {
        Instant now = clock.instant();
        linkRepository.deleteExpired(now);
        long lastId = 0;
        List<Long> batch;
        do {
            batch = requestRepository.findIdsInProgress(now.minus(FIRST_REPEAT), lastId, BATCH);
            for (Long id : batch) {
                lastId = id;
                try {
                    erasures.repeat(requestRepository.findById(id).orElseThrow());
                    transaction.executeWithoutResult(status -> alert(id, now));
                } catch (RuntimeException ex) {
                    log.error("Could not follow up privacy request {}", id, ex);
                }
            }
        } while (batch.size() == BATCH);
    }

    private void alert(Long id, Instant now) {
        PrivacyRequest request = requestRepository.lockById(id).orElseThrow();
        if (request.getStatus() == RequestStatus.IN_PROGRESS && request.getAlertedAt() == null
                && request.getCreatedAt().plus(ALERT_AFTER).isBefore(now)) {
            request.markAlerted(now);
            requestRepository.save(request);
            events.publishEvent(new PrivacyRequestDelayedEvent(id,
                    request.pendingServices().stream().map(Enum::name).toList()));
        }
    }
}
