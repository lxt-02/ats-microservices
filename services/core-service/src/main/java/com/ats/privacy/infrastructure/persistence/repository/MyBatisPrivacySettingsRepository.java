package com.ats.privacy.infrastructure.persistence.repository;

import com.ats.privacy.domain.repository.PrivacySettingsRepository;
import com.ats.privacy.domain.valueobject.PrivacySettings;
import com.ats.privacy.infrastructure.persistence.mapper.PrivacyMyBatisMapper;
import com.ats.privacy.infrastructure.persistence.record.PrivacySettingsRecord;
import org.springframework.stereotype.Repository;

import java.time.Instant;

@Repository
public class MyBatisPrivacySettingsRepository implements PrivacySettingsRepository {

    private final PrivacyMyBatisMapper mapper;

    public MyBatisPrivacySettingsRepository(PrivacyMyBatisMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public PrivacySettings load() {
        return toSettings(mapper.findSettings());
    }

    @Override
    public void save(PrivacySettings settings, String actor, Instant now) {
        PrivacySettings old = toSettings(mapper.lockSettings());
        mapper.updateSettings(settings.daysWithoutConsent(), settings.talentPoolMonths(), settings.requestDueDays());
        mapper.insertSettingsChange(old.toString(), settings.toString(), actor, now);
    }

    @Override
    public Instant retentionSince() {
        return mapper.findSettings().getRetentionSince();
    }

    private static PrivacySettings toSettings(PrivacySettingsRecord record) {
        return new PrivacySettings(record.getDaysWithoutConsent(), record.getTalentPoolMonths(),
                record.getRequestDueDays());
    }
}
