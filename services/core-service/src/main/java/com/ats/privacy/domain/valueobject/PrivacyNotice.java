package com.ats.privacy.domain.valueobject;

import com.ats.privacy.domain.exception.PrivacyRuleViolation;

import java.time.Instant;

public record PrivacyNotice(String version, String content, Instant publishedAt) {

    private static final int MAX_CONTENT = 50_000;

    public PrivacyNotice {
        if (version == null || !version.matches("[A-Za-z0-9.-]{1,20}")) {
            throw PrivacyRuleViolation.invalidField("version",
                    "Use at most 20 letters, digits, dots or dashes for the version.");
        }
        if (content == null || content.isBlank() || content.length() > MAX_CONTENT) {
            throw PrivacyRuleViolation.invalidField("content", "Enter a notice of at most 50,000 characters.");
        }
    }
}
