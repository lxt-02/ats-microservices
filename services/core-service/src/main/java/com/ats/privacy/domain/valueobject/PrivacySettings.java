package com.ats.privacy.domain.valueobject;

import com.ats.privacy.domain.exception.PrivacyRuleViolation;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

/**
 * BRULE-27 and BRULE-29: how long a candidate is kept after the last application has closed, without and with the
 * consent for the talent pool, and how many days an admin has for a request.
 */
public record PrivacySettings(int daysWithoutConsent, int talentPoolMonths, int requestDueDays) {

    /** Candidates agree to "up to 12 months". */
    private static final int MAX_MONTHS = 12;

    public PrivacySettings {
        check("daysWithoutConsent", daysWithoutConsent, 365);
        check("talentPoolMonths", talentPoolMonths, MAX_MONTHS);
        check("requestDueDays", requestDueDays, 90);
    }

    private static void check(String field, int value, int max) {
        if (value < 1 || value > max) {
            throw PrivacyRuleViolation.invalidField(field, "Enter a whole number between 1 and " + max + ".");
        }
    }

    /** {@code consent} is null for a candidate who never agreed to the talent pool. */
    public Instant eraseAfter(Instant lastClosedAt, TalentPoolConsent consent, ZoneId zone) {
        if (consent == null) {
            return lastClosedAt.plus(Duration.ofDays(daysWithoutConsent));
        }
        if (consent.withdrawnAt() != null) {
            return later(lastClosedAt, consent.withdrawnAt()).plus(Duration.ofDays(daysWithoutConsent));
        }
        return later(lastClosedAt, consent.givenAt()).atZone(zone).plusMonths(talentPoolMonths).toInstant();
    }

    /** Whether the candidate may still be contacted: up to this long after the consent was given. */
    public boolean isInTalentPool(TalentPoolConsent consent, Instant now, ZoneId zone) {
        return consent.withdrawnAt() == null
                && consent.givenAt().atZone(zone).plusMonths(talentPoolMonths).toInstant().isAfter(now);
    }

    private static Instant later(Instant a, Instant b) {
        return a.isAfter(b) ? a : b;
    }
}
