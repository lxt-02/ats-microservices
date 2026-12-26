package com.ats.privacy.application.service;

import com.ats.candidate.application.contract.CandidateLifecycle;
import com.ats.job.application.contract.JobAlerts;
import com.ats.privacy.application.contract.PersonalDataHolder;
import com.ats.privacy.application.contract.PersonalDataHolder.Subject;
import com.ats.privacy.application.event.CandidateErasureRequestedEvent;
import com.ats.privacy.application.event.PrivacyRequestFinishedEvent;
import com.ats.privacy.domain.aggregate.PrivacyRequest;
import com.ats.privacy.domain.enums.ErasureService;
import com.ats.privacy.domain.enums.RequestType;
import com.ats.privacy.domain.repository.PrivacyRequestRepository;
import com.ats.privacy.domain.repository.PrivacySettingsRepository;
import com.ats.shared.exception.ResourceNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

/**
 * BRULE-28, the same way for a request and for the nightly retention: the rows of this service change in one
 * transaction, then the files are deleted, and the other services are asked until they confirm.
 */
@Service
public class Erasures {

    private static final Logger log = LoggerFactory.getLogger(Erasures.class);
    private static final String ACTOR = "privacy";

    private final PrivacyRequestRepository requestRepository;
    private final PrivacySettingsRepository settingsRepository;
    private final CandidateLifecycle candidates;
    private final List<PersonalDataHolder> holders;
    private final JobAlerts jobAlerts;
    private final ApplicationEventPublisher events;
    private final TransactionTemplate transaction;
    private final Clock clock;

    public Erasures(PrivacyRequestRepository requestRepository, PrivacySettingsRepository settingsRepository,
                    CandidateLifecycle candidates, List<PersonalDataHolder> holders, JobAlerts jobAlerts,
                    ApplicationEventPublisher events, PlatformTransactionManager transactions, Clock clock) {
        this.requestRepository = requestRepository;
        this.settingsRepository = settingsRepository;
        this.candidates = candidates;
        this.holders = holders;
        this.jobAlerts = jobAlerts;
        this.events = events;
        this.transaction = new TransactionTemplate(transactions);
        this.clock = clock;
    }

    public Subject subject(Long candidateId) {
        return new Subject(candidateId, candidates.findApplicationIds(candidateId));
    }

    /** The caller has locked the candidates. Call {@link #deleteFiles} once this is committed. */
    @Transactional(propagation = Propagation.MANDATORY)
    public PrivacyRequest start(RequestType type, String email, List<Long> candidateIds) {
        Instant now = clock.instant();
        PrivacyRequest request = requestRepository.save(PrivacyRequest.erase(type, email, candidateIds, now,
                settingsRepository.load().requestDueDays()));
        for (Long candidateId : candidateIds) {
            Subject subject = subject(candidateId);
            holders.forEach(holder -> holder.erase(subject, now));
        }
        if (email != null) {
            jobAlerts.forget(email);
        }
        askServices(request);
        return request;
    }

    /** This service is done when its files are gone too. A failure is only logged: the hourly run tries again. */
    public void deleteFiles(Long requestId) {
        try {
            PrivacyRequest request = requestRepository.findById(requestId).orElseThrow();
            boolean done = true;
            for (Long candidateId : request.getCandidateIds()) {
                Subject subject = subject(candidateId);
                for (PersonalDataHolder holder : holders) {
                    done &= holder.deleteFiles(subject);
                }
            }
            if (done) {
                confirm(requestId, ErasureService.CORE);
            }
        } catch (RuntimeException ex) {
            log.error("Could not delete the files of privacy request {}", requestId, ex);
        }
    }

    public void confirm(Long requestId, ErasureService service) {
        transaction.executeWithoutResult(status -> {
            PrivacyRequest request = requestRepository.lockById(requestId)
                    .orElseThrow(() -> new ResourceNotFoundException("Privacy request not found: " + requestId));
            boolean finished = request.confirm(service, ACTOR, clock.instant());
            requestRepository.save(request);
            if (finished && request.getType() == RequestType.ERASURE) {
                events.publishEvent(new PrivacyRequestFinishedEvent(requestId, request.getStatus().name()));
            }
        });
    }

    /** Asks again whoever has not confirmed. */
    public void repeat(PrivacyRequest request) {
        if (request.pendingServices().contains(ErasureService.CORE)) {
            deleteFiles(request.getId());
        }
        transaction.executeWithoutResult(status -> askServices(request));
    }

    private void askServices(PrivacyRequest request) {
        List<String> pending = request.pendingServices().stream().filter(service -> service != ErasureService.CORE)
                .map(Enum::name).toList();
        if (!pending.isEmpty()) {
            events.publishEvent(new CandidateErasureRequestedEvent(request.getId(), pending));
        }
    }
}
