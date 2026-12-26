package com.ats.reporting.api.request;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

/** {@code amount} in VND. {@code source} as in the source report; without {@code jobId} the cost is for all jobs. */
public record RecruitmentCostRequest(
        @NotNull(message = "Date is required") LocalDate date,
        @NotNull(message = "Amount is required") @Positive(message = "Amount must be greater than 0")
        @Digits(integer = 13, fraction = 2, message = "Amount is invalid")
        BigDecimal amount,
        @Size(max = 150, message = "Source must not exceed 150 characters")
        String source,
        Long jobId,
        @Size(max = 500, message = "Description must not exceed 500 characters")
        String description
) {
}
