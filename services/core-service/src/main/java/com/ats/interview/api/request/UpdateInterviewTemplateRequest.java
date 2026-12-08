package com.ats.interview.api.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateInterviewTemplateRequest(
        @Size(max = 255) String name,
        @NotNull(message = "Active is required") Boolean active
) {
}
