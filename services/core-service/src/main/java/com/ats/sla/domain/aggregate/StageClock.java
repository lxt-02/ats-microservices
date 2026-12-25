package com.ats.sla.domain.aggregate;

import com.ats.sla.domain.enums.AlertLevel;
import com.ats.sla.domain.enums.SlaRole;
import com.ats.sla.domain.enums.SlaStage;
import com.ats.sla.domain.valueobject.StageLimit;
import com.ats.sla.domain.valueobject.WorkingCalendar;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

/**
 * The time an application may stay in one stage. The limit and the times are fixed when the stage is entered
 * (BRULE-25); only an interview that is moved or cancelled moves them.
 */
public record StageClock(Long id, Long applicationId, Long jobId, SlaStage stage, int limitHours,
                         SlaRole escalationContact, Instant enteredAt, Instant startsAt, Instant warnAt,
                         Instant dueAt, Instant escalateAt, Instant stoppedAt) {

    private static final int WARNING_PERCENT = 80;
    private static final Duration ESCALATION_DELAY = Duration.ofHours(8);

    public static StageClock start(Long applicationId, Long jobId, StageLimit limit, Instant enteredAt,
                                   Instant startsAt, WorkingCalendar calendar, ZoneId zone) {
        return new StageClock(null, applicationId, jobId, limit.stage(), limit.limitHours(),
                limit.escalationContact(), enteredAt, startsAt, null, null, null, null)
                .restart(startsAt, calendar, zone);
    }

    /** The interview the clock waits for has another end. */
    public StageClock restart(Instant newStart, WorkingCalendar calendar, ZoneId zone) {
        Duration limit = Duration.ofHours(limitHours);
        Instant due = calendar.plus(newStart, limit, zone);
        return new StageClock(id, applicationId, jobId, stage, limitHours, escalationContact, enteredAt, newStart,
                calendar.plus(newStart, limit.multipliedBy(WARNING_PERCENT).dividedBy(100), zone), due,
                calendar.plus(due, ESCALATION_DELAY, zone), stoppedAt);
    }

    /** A warning that comes after the due time would say nothing new. */
    public boolean isDue(AlertLevel level, Instant now) {
        return stoppedAt == null && switch (level) {
            case WARNING -> !now.isBefore(warnAt) && now.isBefore(dueAt);
            case DUE -> !now.isBefore(dueAt);
            case ESCALATION -> !now.isBefore(escalateAt);
        };
    }

    public SlaRole recipientOf(AlertLevel level) {
        return level == AlertLevel.ESCALATION ? escalationContact : stage.owner();
    }
}
