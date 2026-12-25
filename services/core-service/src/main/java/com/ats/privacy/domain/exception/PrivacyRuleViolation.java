package com.ats.privacy.domain.exception;

import com.ats.privacy.domain.enums.RequestStatus;
import com.ats.shared.exception.RuleViolationException;

import java.util.List;
import java.util.Map;

/** Rules of BRULE-26 to BRULE-29. */
public final class PrivacyRuleViolation {

    private PrivacyRuleViolation() {
    }

    /** PRIVACY_R1 (BRULE-26): nobody can apply or be imported without agreeing to the notice. */
    public static RuleViolationException consentRequired() {
        return new RuleViolationException("PRIVACY_R1", "Agreement to the privacy notice is required.", true);
    }

    /** PRIVACY_R2: a new version was published while the form was open. */
    public static RuleViolationException noticeChanged(String currentVersion) {
        return new RuleViolationException("PRIVACY_R2", "The privacy notice has changed. Please read the current "
                + "version and confirm it again.", false, Map.of("currentVersion", currentVersion));
    }

    /** PRIVACY_R3: the link was used, has expired or never existed. */
    public static RuleViolationException linkUnavailable() {
        return new RuleViolationException("PRIVACY_R3",
                "This link is no longer valid. Please request a new one.", false);
    }

    /** PRIVACY_R4: the request is not in a status that allows this. */
    public static RuleViolationException actionNotAllowed(String action, RequestStatus status) {
        return new RuleViolationException("PRIVACY_R4", "Cannot " + action + " a request in status " + status + ".",
                false, Map.of("status", status.name()));
    }

    /** PRIVACY_R5: a value of the settings, a notice or a refusal is missing or not allowed. */
    public static RuleViolationException invalidField(String field, String message) {
        return new RuleViolationException("PRIVACY_R5", message, true, Map.of("fields", List.of(field)));
    }
}
