package com.ats.notification.api.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateEmailTemplateRequest(
        @Size(max = 255) String name,
        @NotBlank(message = "Subject is required") @Size(max = 255) String subject,
        @NotBlank(message = "Body is required") @Size(max = 50000) String bodyHtml,
        @NotNull(message = "Active is required") Boolean active
) {
}
