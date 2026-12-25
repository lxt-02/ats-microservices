package com.ats.sla.domain.exception;

import com.ats.shared.exception.RuleViolationException;

import java.util.List;
import java.util.Map;

public final class SlaRuleViolation {

    private SlaRuleViolation() {
    }

    /** SLA_R1 (UC-04.8): a time limit, working time or holiday that is not allowed. */
    public static RuleViolationException invalidSettings(String field, String message) {
        return new RuleViolationException("SLA_R1", message, true, Map.of("fields", List.of(field)));
    }
}
