package com.ats.privacy.application.usecase;

import com.ats.candidate.application.contract.CandidateLifecycle;
import com.ats.privacy.application.service.Erasures;
import com.ats.privacy.domain.enums.RequestType;
import com.ats.privacy.domain.repository.ConsentRepository;
import com.ats.privacy.domain.repository.PrivacySettingsRepository;
import com.ats.privacy.domain.valueobject.PrivacySettings;
import com.ats.privacy.domain.valueobject.TalentPoolConsent;
import com.ats.shared.infrastructure.time.ClockConfiguration;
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

/**
 * Function 28: erases the candidates whose retention period has ended (BRULE-27). Everything is read again after the
 * candidate has been locked, so a new application or consent is never overlooked.
 */
@Service
public class ApplyRetentionUseCase {

    private static final Logger log = LoggerFactory.getLogger(ApplyRetentionUseCase.class);
    private static final int BATCH = 200;
    private static final int SHORTEST_MONTH = 28;

    private final CandidateLifecycle candidates;
    private final ConsentRepository consentRepository;
    private final PrivacySettingsRepository settingsRepository;
    private final Erasures erasures;
    private final TransactionTemplate transaction;
    private final Clock clock;

    public ApplyRetentionUseCase(CandidateLifecycle candidates, ConsentRepository consentRepository,
                                 PrivacySettingsRepository settingsRepository, Erasures erasures,
                                 PlatformTransactionManager transactions, Clock clock) {
        this.candidates = candidates;
        this.consentRepository = consentRepository;
        this.settingsRepository = settingsRepository;
        this.erasures = erasures;
        this.transaction = new TransactionTemplate(transactions);
        this.clock = clock;
    }

    public void execute() {
        PrivacySettings settings = settingsRepository.load();
        Instant closedBefore = clock.instant().minus(Duration.ofDays(Math.min(settings.daysWithoutConsent(),
                settings.talentPoolMonths() * SHORTEST_MONTH)));
        long lastId = 0;
        List<CandidateLifecycle.State> batch;
        do {
            batch = candidates.findClosed(closedBefore, lastId, BATCH);
            Map<Long, TalentPoolConsent> consents = consentRepository.findTalentPool(
                    batch.stream().map(CandidateLifecycle.State::candidateId).toList());
            for (CandidateLifecycle.State state : batch) {
                lastId = state.candidateId();
                if (hasEnded(state, consents.get(lastId), settings)) {
                    erase(lastId, settings);
                }
            }
        } while (batch.size() == BATCH);
    }

    private void erase(Long candidateId, PrivacySettings settings) {
        try {
            Long requestId = transaction.execute(status -> candidates.lock(candidateId)
                    .filter(state -> !state.hired() && !state.open())
                    .filter(state -> hasEnded(state,
                            consentRepository.findTalentPool(List.of(candidateId)).get(candidateId), settings))
                    .map(state -> erasures.start(RequestType.RETENTION, state.email(), List.of(candidateId)).getId())
                    .orElse(null));
            if (requestId != null) {
                erasures.deleteFiles(requestId);
            }
        } catch (RuntimeException ex) {
            log.error("Could not erase candidate {} after the retention period", candidateId, ex);
        }
    }

    private boolean hasEnded(CandidateLifecycle.State state, TalentPoolConsent consent, PrivacySettings settings) {
        Instant since = settingsRepository.retentionSince();
        Instant start = state.lastClosedAt().isAfter(since) ? state.lastClosedAt() : since;
        return settings.eraseAfter(start, consent, ClockConfiguration.BUSINESS_ZONE).isBefore(clock.instant());
    }
}
