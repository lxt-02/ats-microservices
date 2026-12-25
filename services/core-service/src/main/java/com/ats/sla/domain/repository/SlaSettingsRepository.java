package com.ats.sla.domain.repository;

import com.ats.sla.domain.valueobject.SlaSettings;

import java.time.Instant;

public interface SlaSettingsRepository {

    SlaSettings load();

    /** Replaces the settings and records the change. */
    void save(SlaSettings settings, String actor, Instant now);
}
