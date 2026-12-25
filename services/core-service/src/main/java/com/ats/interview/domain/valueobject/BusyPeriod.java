package com.ats.interview.domain.valueobject;

import java.time.Instant;

/** A time taken by an open slot or a scheduled interview; {@code interviewId} is null for a slot. */
public record BusyPeriod(Instant start, Instant end, Long interviewId) {

    /** The end is not included, so one interview can follow another without a break. */
    public boolean overlaps(Instant otherStart, Instant otherEnd) {
        return start.isBefore(otherEnd) && otherStart.isBefore(end);
    }
}
