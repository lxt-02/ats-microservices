package com.ats.interview.domain.valueobject;

/** {@code userId} is set for hiring managers only (BRULE-02). The email address is in lower case. */
public record Interviewer(String name, String email, Long userId) {
}
