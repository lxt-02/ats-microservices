package com.ats.notification.api.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ShareProfileRequest(
        @NotNull(message = "Application is required") Long applicationId,
        @Size(max = 2000) String message
) {
}
