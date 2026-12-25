package com.ats.sla.api.response;

import com.ats.sla.domain.enums.SlaRole;
import com.ats.sla.domain.valueobject.SlaSettings;
import com.ats.sla.domain.valueobject.StageLimit;
import com.ats.sla.domain.valueobject.WorkingPeriod;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;

public record SlaSettingsResponse(List<Stage> stages, Set<DayOfWeek> workingDays, List<WorkingPeriod> workingHours,
                                  Map<LocalDate, String> holidays) {

    public record Stage(String stage, int limitHours, boolean enabled, SlaRole owner, SlaRole escalationContact) {

        private static Stage of(StageLimit limit) {
            return new Stage(limit.stage().name(), limit.limitHours(), limit.enabled(), limit.stage().owner(),
                    limit.escalationContact());
        }
    }

    public static SlaSettingsResponse of(SlaSettings settings) {
        return new SlaSettingsResponse(settings.stages().stream().map(Stage::of).toList(),
                settings.calendar().days(), settings.calendar().periods(), settings.calendar().holidays());
    }
}
