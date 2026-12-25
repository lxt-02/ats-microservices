package com.ats.sla.application.usecase;

import com.ats.sla.domain.repository.SlaSettingsRepository;
import com.ats.sla.domain.valueobject.SlaSettings;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

/** UC-04.8. New clocks use the new values, running clocks keep their due time. */
@Service
public class ManageSlaSettingsUseCase {

    private final SlaSettingsRepository settingsRepository;
    private final Clock clock;

    public ManageSlaSettingsUseCase(SlaSettingsRepository settingsRepository, Clock clock) {
        this.settingsRepository = settingsRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public SlaSettings get() {
        return settingsRepository.load();
    }

    @Transactional
    public SlaSettings save(SlaSettings settings, String actor) {
        settingsRepository.save(settings, actor, clock.instant());
        return settingsRepository.load();
    }
}
