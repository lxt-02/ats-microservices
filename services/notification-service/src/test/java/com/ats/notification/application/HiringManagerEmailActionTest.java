package com.ats.notification.application;

import com.ats.candidate.application.contract.ApplicationDirectory;
import com.ats.candidate.application.contract.ApplicationInfo;
import com.ats.job.application.contract.JobDirectory;
import com.ats.job.application.contract.JobInfo;
import com.ats.notification.application.usecase.HiringManagerEmailActionUseCase;
import com.ats.notification.domain.aggregate.ActionableEmailToken;
import com.ats.notification.domain.repository.ActionableEmailTokenRepository;
import com.ats.shared.exception.RuleViolationException;
import com.ats.user.application.contract.UserAccountContract;
import com.ats.user.application.response.UserResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** UC-03.1: at which stages the hiring manager can reject from the email (BRULE-12). */
class HiringManagerEmailActionTest {

    private static final Instant NOW = Instant.parse("2026-10-23T03:00:00Z");
    private static final long APPLICATION = 5;
    private static final long JOB = 3;
    private static final long MANAGER = 21;

    private final ApplicationDirectory applications = mock(ApplicationDirectory.class);
    private final ActionableEmailToken token =
            ActionableEmailToken.issue("hash", APPLICATION, MANAGER, Duration.ofHours(48), NOW);

    @ParameterizedTest
    @ValueSource(strings = {"CV_SCREENING", "TECHNICAL_INTERVIEW"})
    void rejectsDuringARound(String status) {
        useCase(status).decide("raw", "REJECT", "Not a fit");
        verify(applications).moveTo(APPLICATION, "REJECTED", "Not a fit", String.valueOf(MANAGER));
    }

    @ParameterizedTest
    @ValueSource(strings = {"NEW", "CV_PASSED", "TECH_PASSED"})
    void betweenTwoRoundsTheRejectionIsRefusedAndTheLinkStaysValid(String status) {
        HiringManagerEmailActionUseCase useCase = useCase(status);
        RuleViolationException refused = assertThrows(RuleViolationException.class,
                () -> useCase.decide("raw", "REJECT", "Not a fit"));
        assertEquals("EMAIL_R6", refused.getRule());
        assertTrue(token.isUsable(NOW));
        verify(applications, never()).addNote(anyLong(), anyLong(), anyString());
    }

    @Test
    void anApprovalIsPossibleBetweenTwoRounds() {
        useCase("CV_PASSED").decide("raw", "APPROVE", null);
        verify(applications).addNote(APPLICATION, MANAGER, "Approved for interview by the hiring manager from email.");
    }

    private HiringManagerEmailActionUseCase useCase(String status) {
        JobDirectory jobs = mock(JobDirectory.class);
        UserAccountContract users = mock(UserAccountContract.class);
        ActionableEmailTokenRepository tokens = mock(ActionableEmailTokenRepository.class);
        when(tokens.findByHash(any())).thenReturn(Optional.of(token));
        when(applications.findById(APPLICATION)).thenReturn(Optional.of(new ApplicationInfo(APPLICATION, "APP-2026-5",
                JOB, 2L, "An", "an@example.com", null, null, status, status, NOW, null, null)));
        when(jobs.findById(JOB)).thenReturn(Optional.of(new JobInfo(JOB, "Backend", 1L, "PUBLISHED", 11L, MANAGER,
                null, true)));
        when(users.findById(MANAGER)).thenReturn(Optional.of(new UserResponse(MANAGER, 1L, "Manager",
                "manager@example.com", null, "HIRING_MANAGER", "SSO", null, UserAccountContract.ACTIVE_STATUS, NOW, NOW,
                "x", "x", true)));
        return new HiringManagerEmailActionUseCase(applications, jobs, users, tokens, null, null, null,
                Clock.fixed(NOW, ZoneOffset.UTC));
    }
}
