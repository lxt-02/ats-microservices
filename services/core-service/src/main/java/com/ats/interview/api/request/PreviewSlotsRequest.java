package com.ats.interview.api.request;

import com.ats.interview.application.command.SlotPlanCommand;
import com.ats.interview.domain.enums.InterviewRound;
import com.ats.interview.domain.service.SlotGenerator;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.time.LocalTime;

/** The times are Vietnam time, e.g. {@code "dailyStart": "09:00"}. Default: 60 minutes with a break of 15. */
public record PreviewSlotsRequest(
        @NotNull(message = "Job is required") Long jobId,
        @NotNull(message = "Round is required") InterviewRound round,
        String interviewerEmail,
        LocalDate from,
        LocalDate to,
        LocalTime dailyStart,
        LocalTime dailyEnd,
        Integer slotMinutes,
        Integer breakMinutes
) {

    public SlotPlanCommand toCommand() {
        return new SlotPlanCommand(jobId, round, interviewerEmail, new SlotGenerator(from, to, dailyStart, dailyEnd,
                slotMinutes == null ? 60 : slotMinutes, breakMinutes == null ? 15 : breakMinutes));
    }
}
