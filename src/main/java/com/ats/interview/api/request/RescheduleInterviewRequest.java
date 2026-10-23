package com.ats.interview.api.request;

import com.ats.interview.application.command.RescheduleInterviewCommand;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.OffsetDateTime;

public record RescheduleInterviewRequest(
        @NotNull(message = "Interview time is required") OffsetDateTime scheduledAt,
        @Min(15) @Max(480) Integer durationMinutes,
        @Size(max = 500) String location
) {

    public RescheduleInterviewCommand toCommand(Long interviewId) {
        return new RescheduleInterviewCommand(interviewId, scheduledAt.toInstant(),
                durationMinutes == null ? 60 : durationMinutes, location);
    }
}
