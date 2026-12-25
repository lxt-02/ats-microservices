package com.ats.interview.api.request;

import com.ats.interview.domain.enums.InterviewRound;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record InviteToBookRequest(
        @NotNull(message = "Job is required") Long jobId,
        @NotNull(message = "Round is required") InterviewRound round,
        @NotEmpty(message = "Choose at least one candidate") @Size(max = 100) List<@NotNull Long> applicationIds
) {
}
