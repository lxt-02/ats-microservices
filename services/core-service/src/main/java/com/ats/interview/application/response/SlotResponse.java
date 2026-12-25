package com.ats.interview.application.response;

import com.ats.interview.domain.valueobject.InterviewSlot;

import java.time.Instant;

public record SlotResponse(Long id, Long jobId, String round, String interviewerName, String interviewerEmail,
                           Instant startsAt, Instant endsAt, String location, String status, Long interviewId) {

    public static SlotResponse of(InterviewSlot slot) {
        return new SlotResponse(slot.id(), slot.jobId(), slot.round().name(), slot.interviewer().name(),
                slot.interviewer().email(), slot.startsAt(), slot.endsAt(), slot.location(), slot.status().name(),
                slot.interviewId());
    }
}
