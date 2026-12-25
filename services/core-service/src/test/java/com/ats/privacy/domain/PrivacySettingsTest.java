package com.ats.privacy.domain;

import com.ats.privacy.domain.valueobject.PrivacySettings;
import com.ats.privacy.domain.valueobject.TalentPoolConsent;
import com.ats.shared.exception.RuleViolationException;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PrivacySettingsTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final Instant CLOSED = Instant.parse("2026-01-10T03:00:00Z");
    private final PrivacySettings settings = new PrivacySettings(30, 12, 20);

    @Test
    void withoutConsentThirtyDays() {
        assertEquals(Instant.parse("2026-02-09T03:00:00Z"), settings.eraseAfter(CLOSED, null, ZONE));
    }

    @Test
    void withConsentTwelveMonthsAfterTheLaterOfBoth() {
        TalentPoolConsent earlier = consent("2025-12-01T03:00:00Z", null);
        TalentPoolConsent later = consent("2026-03-01T03:00:00Z", null);
        assertEquals(Instant.parse("2027-01-10T03:00:00Z"), settings.eraseAfter(CLOSED, earlier, ZONE));
        assertEquals(Instant.parse("2027-03-01T03:00:00Z"), settings.eraseAfter(CLOSED, later, ZONE));
    }

    @Test
    void withdrawingStartsTheShortPeriod() {
        TalentPoolConsent withdrawn = consent("2025-12-01T03:00:00Z", "2026-05-01T03:00:00Z");
        assertEquals(Instant.parse("2026-05-31T03:00:00Z"), settings.eraseAfter(CLOSED, withdrawn, ZONE));
        assertFalse(settings.isInTalentPool(withdrawn, CLOSED, ZONE));
    }

    @Test
    void contactingEndsTwelveMonthsAfterTheConsent() {
        TalentPoolConsent consent = consent("2025-12-01T03:00:00Z", null);
        assertTrue(settings.isInTalentPool(consent, Instant.parse("2026-12-01T02:59:59Z"), ZONE));
        assertFalse(settings.isInTalentPool(consent, Instant.parse("2026-12-01T03:00:00Z"), ZONE));
    }

    @Test
    void valuesOutOfRangeAreRefused() {
        assertThrows(RuleViolationException.class, () -> new PrivacySettings(0, 12, 20));
        assertThrows(RuleViolationException.class, () -> new PrivacySettings(30, 13, 20));
        assertThrows(RuleViolationException.class, () -> new PrivacySettings(30, 12, 91));
    }

    private static TalentPoolConsent consent(String given, String withdrawn) {
        return new TalentPoolConsent(1L, Instant.parse(given), withdrawn == null ? null : Instant.parse(withdrawn));
    }
}
