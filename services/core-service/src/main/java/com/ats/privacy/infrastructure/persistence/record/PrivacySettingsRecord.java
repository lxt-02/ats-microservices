package com.ats.privacy.infrastructure.persistence.record;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** Row of {@code privacy_settings}. */
@Getter
@Setter
@NoArgsConstructor
public class PrivacySettingsRecord {

    private int daysWithoutConsent;
    private int talentPoolMonths;
    private int requestDueDays;
    private Instant retentionSince;
}
