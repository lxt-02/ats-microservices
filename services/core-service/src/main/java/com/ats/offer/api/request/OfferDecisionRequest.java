package com.ats.offer.api.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** {@code comment} is required to reject. */
public record OfferDecisionRequest(
        @NotNull(message = "Decision is required") Decision decision,
        @Size(max = 2000, message = "Comment must not exceed 2,000 characters") String comment
) {

    public enum Decision {
        APPROVE,
        REJECT
    }

    public boolean approve() {
        return decision == Decision.APPROVE;
    }
}
