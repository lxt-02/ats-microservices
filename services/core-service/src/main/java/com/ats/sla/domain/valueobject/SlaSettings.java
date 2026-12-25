package com.ats.sla.domain.valueobject;

import com.ats.sla.domain.enums.SlaStage;
import com.ats.sla.domain.exception.SlaRuleViolation;

import java.util.Comparator;
import java.util.List;

/** Everything an admin maintains in UC-04.8: one limit per stage and the working calendar. */
public record SlaSettings(List<StageLimit> stages, WorkingCalendar calendar) {

    public SlaSettings {
        if (stages == null || stages.size() != SlaStage.values().length
                || stages.stream().map(StageLimit::stage).distinct().count() != stages.size()) {
            throw SlaRuleViolation.invalidSettings("stages", "Every stage needs exactly one time limit.");
        }
        stages = stages.stream().sorted(Comparator.comparing(StageLimit::stage)).toList();
    }

    public StageLimit limitOf(SlaStage stage) {
        return stages.get(stage.ordinal());
    }
}
