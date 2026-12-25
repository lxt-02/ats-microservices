package com.ats.interview.application.response;

import java.time.Instant;
import java.util.List;

/** What the candidate sees. {@code interview} is null before the booking, {@code slots} is empty after the last change. */
public record PublicBookingResponse(String jobTitle, String round, Instant validUntil, Booked interview,
                                    boolean canReschedule, List<Slot> slots) {

    public record Booked(Instant startsAt, Instant endsAt, String location, String interviewerName) {
    }

    public record Slot(Long id, Instant startsAt, Instant endsAt) {
    }
}
