package com.ats.offer.api.request;

import jakarta.validation.constraints.Size;

/** {@code closeApplication} also rejects the candidate; {@code reason} is then required. */
public record WithdrawOfferRequest(
        @Size(max = 2000, message = "Reason must not exceed 2,000 characters") String reason,
        boolean closeApplication
) {
}
