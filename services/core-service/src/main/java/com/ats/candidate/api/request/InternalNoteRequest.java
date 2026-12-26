package com.ats.candidate.api.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record InternalNoteRequest(@NotNull Long authorId, @NotBlank String content) {
}
