package com.ats.privacy.application.usecase;

import com.ats.privacy.domain.repository.ConsentRepository;
import com.ats.privacy.domain.repository.PrivacySettingsRepository;
import com.ats.privacy.domain.valueobject.PrivacyNotice;
import com.ats.privacy.domain.valueobject.PrivacySettings;
import com.ats.shared.exception.ConflictException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;

/** UC-04.9: retention periods and versions of the privacy notice. */
@Service
public class ManagePrivacySettingsUseCase {

    private final PrivacySettingsRepository settingsRepository;
    private final ConsentRepository consentRepository;
    private final Clock clock;

    public ManagePrivacySettingsUseCase(PrivacySettingsRepository settingsRepository,
                                        ConsentRepository consentRepository, Clock clock) {
        this.settingsRepository = settingsRepository;
        this.consentRepository = consentRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PrivacySettings settings() {
        return settingsRepository.load();
    }

    @Transactional
    public PrivacySettings save(PrivacySettings settings, String actor) {
        settingsRepository.save(settings, actor, clock.instant());
        return settingsRepository.load();
    }

    @Transactional(readOnly = true)
    public PrivacyNotice currentNotice() {
        return consentRepository.currentNotice();
    }

    @Transactional(readOnly = true)
    public List<PrivacyNotice> notices() {
        return consentRepository.findNotices();
    }

    /** Earlier consents keep the version they were given for. */
    @Transactional
    public PrivacyNotice publish(String version, String content, String actor) {
        PrivacyNotice notice = new PrivacyNotice(version, content, clock.instant());
        try {
            consentRepository.publish(notice, actor);
        } catch (DuplicateKeyException ex) {
            throw new ConflictException("This version of the notice exists already: " + version);
        }
        return notice;
    }
}
