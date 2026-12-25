package com.ats.privacy.domain.repository;

import com.ats.privacy.domain.valueobject.PrivacySettings;

import java.time.Instant;

public interface PrivacySettingsRepository {

    PrivacySettings load();

    void save(PrivacySettings settings, String actor, Instant now);

    /** Retention periods do not start before this moment. */
    Instant retentionSince();
}
