package com.ats.auth.domain;

import com.ats.auth.domain.aggregate.AuthToken;
import com.ats.auth.domain.aggregate.LoginLockout;
import com.ats.auth.domain.enums.AuthTokenPurpose;
import com.ats.auth.domain.service.PasswordPolicy;
import com.ats.shared.exception.RuleViolationException;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CandidateAccountRulesTest {

    private static final Instant NOW = Instant.parse("2026-10-23T03:00:00Z");

    @Test
    void passwordPolicy() {
        assertDoesNotThrow(() -> PasswordPolicy.check("Secret#2026"));
        RuleViolationException weak = assertThrows(RuleViolationException.class, () -> PasswordPolicy.check("abc"));
        assertEquals("AUTH_R1", weak.getRule());
        assertEquals(List.of("at least 8 characters", "an uppercase letter", "a number", "a special character"),
                weak.getDetails().get("requirements"));
        assertThrows(RuleViolationException.class, () -> PasswordPolicy.check("Password1"));
        assertThrows(RuleViolationException.class, () -> PasswordPolicy.check("Aa1!" + "x".repeat(70)));
    }

    @Test
    void fiveFailuresLockForFifteenMinutes() {
        LoginLockout lockout = LoginLockout.none(1L);
        for (int i = 0; i < 4; i++) {
            assertFalse(lockout.recordFailure(NOW));
        }
        assertTrue(lockout.recordFailure(NOW));
        assertTrue(lockout.isLocked(NOW.plus(Duration.ofMinutes(14))));
        assertFalse(lockout.isLocked(NOW.plus(Duration.ofMinutes(15))));
        // After the lock ends, counting starts again
        assertFalse(lockout.recordFailure(NOW.plus(Duration.ofMinutes(16))));
        assertEquals(1, lockout.getFailedAttempts());
    }

    @Test
    void oneTimeLinks() {
        AuthToken token = AuthToken.issue(1L, AuthTokenPurpose.PASSWORD_RESET, "hash", Duration.ofMinutes(30), NOW);
        assertEquals("AUTH_R2", assertThrows(RuleViolationException.class,
                () -> token.use(AuthTokenPurpose.EMAIL_VERIFICATION, NOW)).getRule());
        assertThrows(RuleViolationException.class,
                () -> token.use(AuthTokenPurpose.PASSWORD_RESET, NOW.plus(Duration.ofMinutes(30))));
        token.use(AuthTokenPurpose.PASSWORD_RESET, NOW.plus(Duration.ofMinutes(29)));
        assertThrows(RuleViolationException.class, () -> token.use(AuthTokenPurpose.PASSWORD_RESET, NOW));
    }
}
