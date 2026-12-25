package com.ats.sla.domain.valueobject;

import com.ats.sla.domain.enums.SlaRole;
import com.ats.sla.domain.enums.SlaStage;
import com.ats.sla.domain.exception.SlaRuleViolation;

/** UC-04.8: the limit of a stage in business hours; a stage that is not enabled has no clock. */
public record StageLimit(SlaStage stage, int limitHours, boolean enabled, SlaRole escalationContact) {

    public static final int MAX_HOURS = 400;

    public StageLimit {
        if (stage == null) {
            throw SlaRuleViolation.invalidSettings("stages", "The stage is required.");
        }
        if (limitHours < 1 || limitHours > MAX_HOURS) {
            throw SlaRuleViolation.invalidSettings("limitHours",
                    "The limit must be a whole number between 1 and " + MAX_HOURS + ".");
        }
        if (escalationContact != SlaRole.HIRING_MANAGER && escalationContact != SlaRole.HR_DIRECTOR) {
            throw SlaRuleViolation.invalidSettings("escalationContact",
                    "The escalation contact must be the hiring manager or the HR director.");
        }
    }
}
