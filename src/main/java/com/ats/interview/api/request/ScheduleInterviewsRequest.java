package com.ats.interview.api.request;

import com.ats.interview.application.command.ScheduleInterviewsCommand;
import com.ats.interview.domain.enums.InterviewRound;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * One or many candidates. Times carry an offset, e.g. {@code 2026-11-02T09:00:00+07:00}.
 * Technical: {@code interviewerName}, {@code interviewerEmail}, optional {@code templateId}.
 * Hiring manager: optional {@code hiringManagerId} (default: the job's hiring manager).
 */
public record ScheduleInterviewsRequest(
        @NotNull(message = "Round is required") InterviewRound round,
        @NotEmpty(message = "Choose at least one candidate") @Size(max = 50) List<@Valid Item> candidates,
        @Min(value = 15, message = "Duration must be at least 15 minutes")
        @Max(value = 480, message = "Duration must be at most 480 minutes") Integer durationMinutes,
        @Size(max = 500, message = "Location / meeting link must not exceed 500 characters") String location,
        @Size(max = 255) String interviewerName,
        @Email(message = "Interviewer email is invalid") @Size(max = 255) String interviewerEmail,
        Long hiringManagerId,
        Long templateId
) {

    public record Item(
            @NotNull(message = "Application is required") Long applicationId,
            @NotNull(message = "Interview time is required") OffsetDateTime scheduledAt
    ) {
    }

    public ScheduleInterviewsCommand toCommand() {
        return new ScheduleInterviewsCommand(round, candidates.stream()
                .map(item -> new ScheduleInterviewsCommand.Item(item.applicationId(), item.scheduledAt().toInstant()))
                .toList(), durationMinutes == null ? 60 : durationMinutes, location, interviewerName,
                interviewerEmail, hiringManagerId, templateId);
    }
}
