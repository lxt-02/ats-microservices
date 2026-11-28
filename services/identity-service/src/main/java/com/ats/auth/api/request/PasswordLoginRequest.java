package com.ats.auth.api.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PasswordLoginRequest(
        @NotBlank(message = "Email is required") @Size(max = 255) String email,
        @NotBlank(message = "Password is required") @Size(max = 128) String password
) {
}
