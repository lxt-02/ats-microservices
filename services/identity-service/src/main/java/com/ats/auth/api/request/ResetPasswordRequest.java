package com.ats.auth.api.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ResetPasswordRequest(
        @NotBlank(message = "Token is required") @Size(max = 200) String token,
        @NotBlank(message = "Password is required") @Size(max = 128) String newPassword
) {
}
