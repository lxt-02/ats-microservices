package com.ats.auth.domain.service;

import com.ats.auth.domain.exception.AccountRuleViolation;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** NFR-SEC-02: at least 8 characters with an uppercase letter, a number and a special character. */
public final class PasswordPolicy {

    public static final int MIN_LENGTH = 8;
    /** BCrypt only uses the first 72 bytes. */
    public static final int MAX_BYTES = 72;

    private PasswordPolicy() {
    }

    public static void check(String password) {
        List<String> problems = new ArrayList<>();
        if (password == null || password.length() < MIN_LENGTH) {
            problems.add("at least " + MIN_LENGTH + " characters");
        }
        if (password == null || password.chars().noneMatch(Character::isUpperCase)) {
            problems.add("an uppercase letter");
        }
        if (password == null || password.chars().noneMatch(Character::isDigit)) {
            problems.add("a number");
        }
        if (password == null || password.chars().allMatch(Character::isLetterOrDigit)) {
            problems.add("a special character");
        }
        if (password != null && password.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            problems.add("at most " + MAX_BYTES + " bytes");
        }
        if (!problems.isEmpty()) {
            throw AccountRuleViolation.weakPassword(problems);
        }
    }
}
