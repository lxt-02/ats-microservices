package com.ats.notification.domain.exception;

import com.ats.shared.exception.RuleViolationException;

import java.util.Map;
import java.util.Set;

public final class NotificationRuleViolation {

    private NotificationRuleViolation() {
    }

    /** EMAIL_R1 (UC-04.4): a template may only use the variables of its email type. */
    public static RuleViolationException unknownVariables(Set<String> unknown, Set<String> allowed) {
        return new RuleViolationException("EMAIL_R1", "Unknown template variables: " + String.join(", ", unknown)
                + ".", true, Map.of("unknown", unknown, "allowed", allowed));
    }

    /** EMAIL_R2: the actionable link was already used or has expired. */
    public static RuleViolationException actionLinkInvalid() {
        return new RuleViolationException("EMAIL_R2", "This link has expired or has already been used.", false);
    }

    /** EMAIL_R3: the candidate can no longer be approved or rejected from email. */
    public static RuleViolationException actionNotPossible(String status) {
        return new RuleViolationException("EMAIL_R3",
                "This candidate can no longer be approved or rejected from email.", false, Map.of("status", status));
    }

    /** EMAIL_R6 (BRULE-12): a candidate is rejected during a round, not between two rounds. The link stays valid. */
    public static RuleViolationException rejectionNotPossible(String status) {
        return new RuleViolationException("EMAIL_R6", "This candidate can only be rejected during the CV review or the "
                + "technical interview. Please contact the recruiter.", false, Map.of("status", status));
    }

    /** EMAIL_R4: the job has no hiring manager to share the profile with. */
    public static RuleViolationException noHiringManager() {
        return new RuleViolationException("EMAIL_R4", "This job has no hiring manager.", false);
    }

    /** EMAIL_R5: only failed emails can be sent again. */
    public static RuleViolationException notRetryable() {
        return new RuleViolationException("EMAIL_R5", "Only failed, non-confidential emails can be sent again.",
                false);
    }
}
