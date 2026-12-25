package com.ats.sla.domain.valueobject;

import com.ats.sla.domain.exception.SlaRuleViolation;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/** BRULE-25: business hours, the working periods of the working days that are not holidays. */
public record WorkingCalendar(Set<DayOfWeek> days, List<WorkingPeriod> periods, Map<LocalDate, String> holidays) {

    private static final int MAX_PERIODS = 5;
    private static final int MAX_HOLIDAYS = 500;
    private static final int MAX_NAME = 150;

    public WorkingCalendar {
        if (days == null || days.isEmpty()) {
            throw SlaRuleViolation.invalidSettings("workingDays", "Choose at least one working day.");
        }
        if (periods == null || periods.isEmpty() || periods.size() > MAX_PERIODS) {
            throw SlaRuleViolation.invalidSettings("workingHours", "Enter between 1 and 5 working periods.");
        }
        days = Collections.unmodifiableSet(new TreeSet<>(days));
        periods = periods.stream().peek(WorkingCalendar::check)
                .sorted(Comparator.comparing(WorkingPeriod::start)).toList();
        for (int i = 1; i < periods.size(); i++) {
            if (periods.get(i).start().isBefore(periods.get(i - 1).end())) {
                throw SlaRuleViolation.invalidSettings("workingHours", "Working periods must not overlap.");
            }
        }
        holidays = Collections.unmodifiableMap(new TreeMap<>(holidays == null ? Map.of() : holidays));
        if (holidays.size() > MAX_HOLIDAYS || holidays.values().stream()
                .anyMatch(name -> name == null || name.isBlank() || name.length() > MAX_NAME)) {
            throw SlaRuleViolation.invalidSettings("holidays",
                    "Enter at most 500 holidays, each with a name of at most 150 characters.");
        }
    }

    private static void check(WorkingPeriod period) {
        if (period == null || period.start() == null || period.end() == null
                || !period.start().isBefore(period.end())) {
            throw SlaRuleViolation.invalidSettings("workingHours", "A working period must end after it starts.");
        }
    }

    public boolean isWorkingDay(LocalDate day) {
        return days.contains(day.getDayOfWeek()) && !holidays.containsKey(day);
    }

    /** The moment when this much working time has passed since {@code start}. */
    public Instant plus(Instant start, Duration workingTime, ZoneId zone) {
        Duration left = workingTime;
        for (LocalDate day = LocalDate.ofInstant(start, zone); ; day = day.plusDays(1)) {
            if (!isWorkingDay(day)) {
                continue;
            }
            for (WorkingPeriod period : periods) {
                Instant from = later(start, day.atTime(period.start()).atZone(zone).toInstant());
                Duration available = Duration.between(from, day.atTime(period.end()).atZone(zone).toInstant());
                if (available.compareTo(left) >= 0) {
                    return from.plus(left);
                }
                if (available.isPositive()) {
                    left = left.minus(available);
                }
            }
        }
    }

    /** The working time between two moments; negative when {@code end} is before {@code start}. */
    public Duration between(Instant start, Instant end, ZoneId zone) {
        if (end.isBefore(start)) {
            return between(end, start, zone).negated();
        }
        Duration total = Duration.ZERO;
        LocalDate last = LocalDate.ofInstant(end, zone);
        for (LocalDate day = LocalDate.ofInstant(start, zone); !day.isAfter(last); day = day.plusDays(1)) {
            if (!isWorkingDay(day)) {
                continue;
            }
            for (WorkingPeriod period : periods) {
                Instant from = later(start, day.atTime(period.start()).atZone(zone).toInstant());
                Instant periodEnd = day.atTime(period.end()).atZone(zone).toInstant();
                Instant to = periodEnd.isBefore(end) ? periodEnd : end;
                if (from.isBefore(to)) {
                    total = total.plus(Duration.between(from, to));
                }
            }
        }
        return total;
    }

    private static Instant later(Instant a, Instant b) {
        return a.isAfter(b) ? a : b;
    }
}
