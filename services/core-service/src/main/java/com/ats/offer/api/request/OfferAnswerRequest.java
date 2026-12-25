package com.ats.offer.api.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** {@code reason} is optional and only kept when the candidate declines. */
public record OfferAnswerRequest(
        @NotNull(message = "Choose to accept or decline the offer") Boolean accepted,
        @Size(max = 1000, message = "Reason must not exceed 1,000 characters") String reason
) {
}
