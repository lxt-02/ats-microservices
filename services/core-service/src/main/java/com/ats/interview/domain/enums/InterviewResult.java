package com.ats.interview.domain.enums;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Optional;

public enum InterviewResult {
    PASS,
    FAIL;

    /** "Pass", "Passed", "Đạt" → PASS; "Fail", "Failed", "Không đạt" → FAIL. */
    public static Optional<InterviewResult> parse(String value) {
        if (value == null) {
            return Optional.empty();
        }
        String normalized = Normalizer.normalize(value, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .replace('đ', 'd').replace('Đ', 'D').trim().toLowerCase(Locale.ROOT);
        return switch (normalized) {
            case "pass", "passed", "dat", "yes" -> Optional.of(PASS);
            case "fail", "failed", "khong dat", "no" -> Optional.of(FAIL);
            default -> Optional.empty();
        };
    }
}
