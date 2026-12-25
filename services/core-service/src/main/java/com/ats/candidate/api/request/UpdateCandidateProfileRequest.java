package com.ats.candidate.api.request;

import com.ats.candidate.application.command.UpdateCandidateProfileCommand;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.Set;

/** {@code experienceYears} is left as it is when it is not sent. */
public record UpdateCandidateProfileRequest(
        @Size(max = 255, message = "Full name must not exceed 255 characters")
        String fullName,
        @Email(message = "Please enter a valid email address.")
        @Size(max = 255)
        String email,
        @Pattern(regexp = "^\\+?[0-9][0-9 .-]{7,18}[0-9]$", message = "Please enter a valid phone number.")
        String phone,
        Set<Long> skillIds,
        @DecimalMin(value = "0", message = "Years of experience must be between 0 and 60")
        @DecimalMax(value = "60", message = "Years of experience must be between 0 and 60")
        @Digits(integer = 2, fraction = 1, message = "Years of experience accepts one decimal place")
        BigDecimal experienceYears
) {

    public UpdateCandidateProfileCommand toCommand(Long candidateId) {
        return new UpdateCandidateProfileCommand(candidateId, fullName, email, phone, skillIds, experienceYears);
    }
}
