package com.ats.matching.api.request;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.Set;

/** {@code confirmed}: invite also those who were invited to another job in the last 30 days. */
public record InviteCandidatesRequest(
        @NotEmpty(message = "Select at least one candidate.")
        @Size(max = 20, message = "You can invite at most 20 candidates at a time.")
        Set<@NotNull Long> candidateIds,
        Boolean confirmed
) {
}
