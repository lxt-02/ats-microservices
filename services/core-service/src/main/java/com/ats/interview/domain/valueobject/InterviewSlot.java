package com.ats.interview.domain.valueobject;

import com.ats.interview.domain.enums.InterviewRound;
import com.ats.interview.domain.enums.SlotStatus;

import java.time.Duration;
import java.time.Instant;

/** A time of one interviewer that a candidate of the job can book. */
public record InterviewSlot(Long id, Long jobId, InterviewRound round, Interviewer interviewer, Long templateId,
                            Instant startsAt, Instant endsAt, String location, SlotStatus status, Long interviewId) {

    public int durationMinutes() {
        return (int) Duration.between(startsAt, endsAt).toMinutes();
    }
}
