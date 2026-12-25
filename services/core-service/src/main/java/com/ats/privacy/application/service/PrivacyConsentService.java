package com.ats.privacy.application.service;

import com.ats.privacy.application.contract.PrivacyConsents;
import com.ats.privacy.domain.exception.PrivacyRuleViolation;
import com.ats.privacy.domain.repository.ConsentRepository;
import com.ats.privacy.domain.repository.PrivacySettingsRepository;
import com.ats.privacy.domain.valueobject.PrivacySettings;
import com.ats.privacy.domain.valueobject.TalentPoolConsent;
import com.ats.shared.infrastructure.time.ClockConfiguration;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class PrivacyConsentService implements PrivacyConsents {

    private final ConsentRepository consentRepository;
    private final PrivacySettingsRepository settingsRepository;
    private final Clock clock;

    public PrivacyConsentService(ConsentRepository consentRepository, PrivacySettingsRepository settingsRepository,
                                 Clock clock) {
        this.consentRepository = consentRepository;
        this.settingsRepository = settingsRepository;
        this.clock = clock;
    }

    @Override
    public void ensureAgreed(boolean agreed, String noticeVersion) {
        if (!agreed) {
            throw PrivacyRuleViolation.consentRequired();
        }
        String current = consentRepository.currentNotice().version();
        if (noticeVersion != null && !noticeVersion.isBlank() && !noticeVersion.trim().equals(current)) {
            throw PrivacyRuleViolation.noticeChanged(current);
        }
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void record(Long candidateId, boolean talentPool, String givenBy, Instant now) {
        String version = consentRepository.currentNotice().version();
        consentRepository.give(candidateId, false, version, givenBy, now);
        if (talentPool) {
            consentRepository.give(candidateId, true, version, givenBy, now);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Set<Long> findInTalentPool(Collection<Long> candidateIds) {
        PrivacySettings settings = settingsRepository.load();
        Instant now = clock.instant();
        return consentRepository.findTalentPool(candidateIds).values().stream()
                .filter(consent -> settings.isInTalentPool(consent, now, ClockConfiguration.BUSINESS_ZONE))
                .map(TalentPoolConsent::candidateId).collect(Collectors.toSet());
    }
}
