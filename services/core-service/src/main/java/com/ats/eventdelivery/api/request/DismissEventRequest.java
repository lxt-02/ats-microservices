package com.ats.eventdelivery.api.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DismissEventRequest(
        @NotBlank(message = "Enter a reason")
        @Size(max = 500, message = "Reason must not exceed 500 characters")
        String reason
) {
}
