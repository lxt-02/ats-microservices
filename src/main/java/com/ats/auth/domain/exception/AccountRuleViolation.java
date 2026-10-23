package com.ats.auth.domain.exception;

import com.ats.shared.exception.RuleViolationException;

import java.util.List;
import java.util.Map;

/** Candidate account rules (UC-01.7 – UC-01.10). */
public final class AccountRuleViolation {

    private AccountRuleViolation() {
    }

    /** AUTH_R1 (NFR-SEC-02). */
    public static RuleViolationException weakPassword(List<String> missing) {
        return new RuleViolationException("AUTH_R1", "Password must contain " + String.join(", ", missing) + ".",
                true, Map.of("requirements", missing));
    }

    /** AUTH_R2: the link was already used, expired or is not for this action. */
    public static RuleViolationException invalidLink() {
        return new RuleViolationException("AUTH_R2", "This link is invalid or has expired. Please request a new one.",
                false);
    }

    /** AUTH_R3 (UC-01.7 alternative 3a). */
    public static RuleViolationException emailAlreadyRegistered() {
        return new RuleViolationException("AUTH_R3", "Email already registered", false);
    }
}
