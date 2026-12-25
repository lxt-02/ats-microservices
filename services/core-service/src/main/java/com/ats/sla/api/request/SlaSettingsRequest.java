package com.ats.sla.api.request;

import com.ats.sla.domain.enums.SlaRole;
import com.ats.sla.domain.enums.SlaStage;
import com.ats.sla.domain.exception.SlaRuleViolation;
import com.ats.sla.domain.valueobject.SlaSettings;
import com.ats.sla.domain.valueobject.StageLimit;
import com.ats.sla.domain.valueobject.WorkingCalendar;
import com.ats.sla.domain.valueobject.WorkingPeriod;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** {@code holidays}: name per date, e.g. {@code {"2027-01-01": "New Year"}}. */
public record SlaSettingsRequest(List<Stage> stages, Set<DayOfWeek> workingDays, List<WorkingPeriod> workingHours,
                                 Map<LocalDate, String> holidays) {

    /** {@code limitHours} is a decimal, so that 2.5 is refused and not cut to 2. */
    public record Stage(SlaStage stage, BigDecimal limitHours, Boolean enabled, SlaRole escalationContact) {

        private StageLimit toLimit() {
            if (limitHours == null || limitHours.stripTrailingZeros().scale() > 0
                    || limitHours.abs().compareTo(BigDecimal.valueOf(StageLimit.MAX_HOURS)) > 0) {
                throw SlaRuleViolation.invalidSettings("limitHours",
                        "The limit must be a whole number between 1 and " + StageLimit.MAX_HOURS + ".");
            }
            return new StageLimit(stage, limitHours.intValueExact(), !Boolean.FALSE.equals(enabled),
                    escalationContact);
        }
    }

    public SlaSettings toSettings() {
        return new SlaSettings(stages == null ? null : stages.stream().map(Stage::toLimit).toList(),
                new WorkingCalendar(workingDays, workingHours, holidays));
    }
}
