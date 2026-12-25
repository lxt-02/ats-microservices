package com.ats.privacy.api.request;

import com.ats.privacy.domain.valueobject.PrivacySettings;
import jakarta.validation.constraints.NotNull;

public record PrivacySettingsRequest(@NotNull Integer daysWithoutConsent, @NotNull Integer talentPoolMonths,
                                     @NotNull Integer requestDueDays) {

    public PrivacySettings toSettings() {
        return new PrivacySettings(daysWithoutConsent, talentPoolMonths, requestDueDays);
    }
}
