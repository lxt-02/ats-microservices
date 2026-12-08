package com.ats.interview.domain.valueobject;

/** One problem found in an Interview Notes file; {@code field} is the template label. */
public record NotesFieldError(String field, String message) {
}
