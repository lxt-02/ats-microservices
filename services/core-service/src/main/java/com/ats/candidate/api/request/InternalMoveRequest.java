package com.ats.candidate.api.request;

import jakarta.validation.constraints.NotBlank;

public record InternalMoveRequest(@NotBlank String toStatus, String note, @NotBlank String actor) {
}
