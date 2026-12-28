package com.ats.job.api.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Without any filter the subscriber hears about every job. */
public record JobAlertRequest(
        @NotBlank(message = "Email is required") @Email(message = "Email is invalid")
        @Size(max = 255, message = "Email must not exceed 255 characters")
        String email,
        @Size(max = 200, message = "Keyword must not exceed 200 characters")
        String keyword,
        Long departmentId,
        @Size(max = 200, message = "Location must not exceed 200 characters")
        String location
) {
}
