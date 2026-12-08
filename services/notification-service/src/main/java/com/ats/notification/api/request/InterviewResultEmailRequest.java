package com.ats.notification.api.request;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

public record InterviewResultEmailRequest(
        @NotEmpty(message = "Choose at least one interview") @Size(max = 200) List<Long> interviewIds
) {
}
