package com.ats.sla.domain;

import com.ats.shared.exception.RuleViolationException;
import com.ats.sla.domain.aggregate.StageClock;
import com.ats.sla.domain.enums.AlertLevel;
import com.ats.sla.domain.enums.SlaRole;
import com.ats.sla.domain.enums.SlaStage;
import com.ats.sla.domain.valueobject.StageLimit;
import com.ats.sla.domain.valueobject.WorkingCalendar;
import com.ats.sla.domain.valueobject.WorkingPeriod;
import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** SRS 3.10.2. */
class WorkingCalendarTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final List<WorkingPeriod> HOURS = List.of(period("13:00", "17:30"), period("08:30", "12:00"));
    private static final Set<DayOfWeek> WEEK = EnumSet.range(DayOfWeek.MONDAY, DayOfWeek.FRIDAY);
    private static final WorkingCalendar CALENDAR = new WorkingCalendar(WEEK, HOURS, Map.of());

    @Test
    void aLimitAcrossTheWeekend() {
        assertEquals(at("2026-12-23T16:30"), CALENDAR.plus(at("2026-12-18T16:30"), Duration.ofHours(24), ZONE));
        assertEquals(Duration.ofHours(24), CALENDAR.between(at("2026-12-18T16:30"), at("2026-12-23T16:30"), ZONE));
    }

    @Test
    void afterAnInterview() {
        assertEquals(at("2026-12-23T10:00"), CALENDAR.plus(at("2026-12-21T10:00"), Duration.ofHours(16), ZONE));
    }

    @Test
    void timeOutsideWorkingHoursDoesNotCount() {
        // Entered on Saturday night: the full Monday, up to its last minute
        assertEquals(at("2026-12-21T17:30"), CALENDAR.plus(at("2026-12-19T23:00"), Duration.ofHours(8), ZONE));
        assertEquals(at("2026-12-21T13:30"), CALENDAR.plus(at("2026-12-21T12:20"), Duration.ofMinutes(30), ZONE));
        assertEquals(Duration.ZERO, CALENDAR.between(at("2026-12-19T09:00"), at("2026-12-21T08:00"), ZONE));
        assertEquals(Duration.ofHours(-1), CALENDAR.between(at("2026-12-21T14:00"), at("2026-12-21T12:00"), ZONE));
    }

    @Test
    void holidaysAreSkipped() {
        WorkingCalendar calendar = new WorkingCalendar(WEEK, HOURS, Map.of(LocalDate.of(2027, 1, 1), "New Year"));
        assertEquals(at("2027-01-04T10:30"), calendar.plus(at("2026-12-31T16:30"), Duration.ofHours(3), ZONE));
        assertFalse(calendar.isWorkingDay(LocalDate.of(2027, 1, 1)));
    }

    @Test
    void everyAlertHasItsTime() {
        StageClock clock = StageClock.start(1L, 2L, new StageLimit(SlaStage.HM_INTERVIEW, 10, true,
                SlaRole.HR_DIRECTOR), at("2026-12-20T10:00"), at("2026-12-21T08:30"), CALENDAR, ZONE);
        assertEquals(at("2026-12-21T17:30"), clock.warnAt());
        assertEquals(at("2026-12-22T10:30"), clock.dueAt());
        assertEquals(at("2026-12-23T10:30"), clock.escalateAt());
        assertTrue(clock.isDue(AlertLevel.WARNING, at("2026-12-22T08:00")));
        // After a downtime only the later alert
        assertFalse(clock.isDue(AlertLevel.WARNING, at("2026-12-22T10:30")));
        assertTrue(clock.isDue(AlertLevel.DUE, at("2026-12-22T10:30")));
        assertEquals(SlaRole.HIRING_MANAGER, clock.recipientOf(AlertLevel.DUE));
        assertEquals(SlaRole.HR_DIRECTOR, clock.recipientOf(AlertLevel.ESCALATION));
    }

    @Test
    void settingsAreChecked() {
        assertThrows(RuleViolationException.class, () -> new WorkingCalendar(Set.of(), HOURS, Map.of()));
        assertThrows(RuleViolationException.class, () -> new WorkingCalendar(WEEK, List.of(), Map.of()));
        assertThrows(RuleViolationException.class, () -> new WorkingCalendar(WEEK,
                List.of(period("08:30", "12:00"), period("11:00", "17:30")), Map.of()));
        for (int hours : new int[]{0, 401}) {
            assertThrows(RuleViolationException.class,
                    () -> new StageLimit(SlaStage.NEW, hours, true, SlaRole.HIRING_MANAGER));
        }
    }

    private static WorkingPeriod period(String start, String end) {
        return new WorkingPeriod(LocalTime.parse(start), LocalTime.parse(end));
    }

    private static Instant at(String time) {
        return LocalDateTime.parse(time).atZone(ZONE).toInstant();
    }
}
