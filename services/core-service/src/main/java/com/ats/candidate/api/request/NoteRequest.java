package com.ats.candidate.api.request;

import com.ats.candidate.domain.enums.NoteType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Evaluation note; {@code type} is PRE_SCREEN when it is left out. */
public record NoteRequest(
        @NotBlank(message = "This field is required.")
        @Size(max = 2000, message = "Note must not exceed 2,000 characters")
        String content,
        NoteType type
) {
}
