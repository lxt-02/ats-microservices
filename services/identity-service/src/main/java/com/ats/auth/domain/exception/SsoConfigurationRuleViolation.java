package com.ats.auth.domain.exception;

import com.ats.shared.exception.RuleViolationException;

/** SSO configuration rules. */
public final class SsoConfigurationRuleViolation {

    private SsoConfigurationRuleViolation() {
    }

    /** R1: a deleted configuration cannot be changed. */
    public static RuleViolationException deletedCannotBeChanged() {
        return new RuleViolationException("SSO_R1", "Deleted SSO configuration cannot be changed", false);
    }

    /** R2: the secret itself is not stored, only where to find it. */
    public static RuleViolationException invalidSecretName() {
        return new RuleViolationException("SSO_R2", "Enter the name of the environment variable that has the client"
                + " secret, not the secret itself. The name starts with ATS_SSO_.", true);
    }

    /** R3. */
    public static RuleViolationException insecureIssuer() {
        return new RuleViolationException("SSO_R3", "The issuer URI must start with https://", true);
    }

    /** R4 (UC-04.1, step 3): the identity provider was not found at this address. */
    public static RuleViolationException connectionFailed(String reason) {
        return new RuleViolationException("SSO_R4", "Could not connect to the identity provider: " + reason, true);
    }

    /** R5: the environment variable is not set. */
    public static RuleViolationException secretMissing(String name) {
        return new RuleViolationException("SSO_R5", "The environment variable " + name + " is not set in"
                + " identity-service.", true);
    }
}
