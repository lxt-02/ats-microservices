package com.ats.privacy.api.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PersonalDataLinkRequest(
        @NotBlank(message = "Please enter a valid email address.")
        @Email(message = "Please enter a valid email address.")
        @Size(max = 255, message = "Please enter a valid email address.")
        String email
) {
}
