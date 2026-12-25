package com.ats.interview.api.request;

import com.ats.interview.application.command.PublishSlotsCommand;
import com.ats.interview.domain.enums.InterviewRound;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.time.OffsetDateTime;
import java.util.List;

/** {@code startTimes}: the ticked times of the preview. */
public record PublishSlotsRequest(
        @NotNull(message = "Job is required") Long jobId,
        @NotNull(message = "Round is required") InterviewRound round,
        String interviewerName,
        String interviewerEmail,
        Long templateId,
        String location,
        Integer slotMinutes,
        @NotEmpty(message = "Choose at least one slot") List<@NotNull OffsetDateTime> startTimes
) {

    public PublishSlotsCommand toCommand() {
        return new PublishSlotsCommand(jobId, round, interviewerName, interviewerEmail, templateId, location,
                slotMinutes == null ? 60 : slotMinutes, startTimes.stream().map(OffsetDateTime::toInstant).toList());
    }
}
