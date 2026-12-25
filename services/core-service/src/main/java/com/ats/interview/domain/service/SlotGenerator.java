package com.ats.interview.domain.service;

import com.ats.interview.domain.exception.InterviewRuleViolation;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * SCR-SLOT-001: the slots of a daily time window on every day of a date range, with a break between them. Times that
 * have passed are left out.
 */
public record SlotGenerator(LocalDate from, LocalDate to, LocalTime dailyStart, LocalTime dailyEnd, int slotMinutes,
                            int breakMinutes) {

    public static final Set<Integer> SLOT_LENGTHS = Set.of(30, 45, 60, 90);
    private static final Set<Integer> BREAKS = Set.of(0, 10, 15, 30);
    private static final int MAX_DAYS = 30;

    public SlotGenerator {
        if (from == null || to == null || to.isBefore(from) || ChronoUnit.DAYS.between(from, to) >= MAX_DAYS) {
            throw InterviewRuleViolation.invalidSlots("Choose a date range of at most 30 days.");
        }
        checkLength(slotMinutes);
        if (!BREAKS.contains(breakMinutes)) {
            throw InterviewRuleViolation.invalidSlots("The break must be 0, 10, 15 or 30 minutes.");
        }
        if (dailyStart == null || dailyEnd == null
                || Duration.between(dailyStart, dailyEnd).toMinutes() < slotMinutes) {
            throw InterviewRuleViolation.invalidSlots("The daily time window must fit at least one slot.");
        }
    }

    public static void checkLength(int slotMinutes) {
        if (!SLOT_LENGTHS.contains(slotMinutes)) {
            throw InterviewRuleViolation.invalidSlots("The slot length must be 30, 45, 60 or 90 minutes.");
        }
    }

    public List<Instant> startTimes(ZoneId zone, Instant now) {
        if (from.isBefore(LocalDate.ofInstant(now, zone))) {
            throw InterviewRuleViolation.invalidSlots("The date range must not be in the past.");
        }
        long windowMinutes = Duration.between(dailyStart, dailyEnd).toMinutes();
        List<Instant> starts = new ArrayList<>();
        for (LocalDate day = from; !day.isAfter(to); day = day.plusDays(1)) {
            Instant dayStart = day.atTime(dailyStart).atZone(zone).toInstant();
            for (long offset = 0; offset + slotMinutes <= windowMinutes; offset += slotMinutes + breakMinutes) {
                Instant start = dayStart.plus(offset, ChronoUnit.MINUTES);
                if (start.isAfter(now)) {
                    starts.add(start);
                }
            }
        }
        return starts;
    }
}
