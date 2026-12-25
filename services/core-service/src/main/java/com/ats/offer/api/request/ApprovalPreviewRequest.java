package com.ats.offer.api.request;

import com.ats.offer.domain.enums.OfferCurrency;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record ApprovalPreviewRequest(
        @NotNull(message = "This field is required.") @Positive BigDecimal baseSalary,
        @NotNull(message = "This field is required.") OfferCurrency currency
) {
}
