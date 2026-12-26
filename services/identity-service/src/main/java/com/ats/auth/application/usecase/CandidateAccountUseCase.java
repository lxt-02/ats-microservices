package com.ats.auth.application.usecase;

import com.ats.auth.application.port.out.PasswordHasher;
import com.ats.auth.application.response.LoginResponse;
import com.ats.auth.application.service.AccountTokenService;
import com.ats.auth.application.service.AuthSessionService;
import com.ats.auth.application.service.LoginFailureWatch;
import com.ats.auth.domain.aggregate.LoginLockout;
import com.ats.auth.domain.enums.AuthTokenPurpose;
import com.ats.auth.domain.exception.AccountRuleViolation;
import com.ats.auth.domain.repository.LoginLockoutRepository;
import com.ats.auth.domain.repository.RefreshTokenRepository;
import com.ats.auth.domain.service.PasswordPolicy;
import com.ats.shared.exception.AuthenticationFailedException;
import com.ats.shared.exception.ConflictException;
import com.ats.shared.security.CurrentUser;
import com.ats.shared.security.Roles;
import com.ats.user.application.contract.UserAccountContract;
import com.ats.user.application.contract.UserAccountContract.LocalCredentials;
import com.ats.user.application.response.UserResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;

/**
 * Candidate accounts with email and password: UC-01.7 Register (logged in at once, verification email sent),
 * UC-01.9 Login (NFR-SEC-03 lockout), UC-01.10 Forgot Password, and email verification. Internal users sign in
 * through SSO only (NFR-SEC-01), so password login is for candidates.
 */
@Service
public class CandidateAccountUseCase {

    private static final Logger log = LoggerFactory.getLogger(CandidateAccountUseCase.class);
    private static final String INVALID = "Invalid email or password";
    private static final int MAX_NAME = 255;

    private final UserAccountContract users;
    private final PasswordHasher passwordHasher;
    private final AuthSessionService sessions;
    private final AccountTokenService accountTokens;
    private final LoginLockoutRepository lockouts;
    private final RefreshTokenRepository refreshTokens;
    private final LoginFailureWatch failureWatch;
    private final Clock clock;
    /** Compared against when the email is unknown, so both paths take about as long. */
    private final String dummyHash;

    public CandidateAccountUseCase(UserAccountContract users, PasswordHasher passwordHasher,
                                   AuthSessionService sessions, AccountTokenService accountTokens,
                                   LoginLockoutRepository lockouts, RefreshTokenRepository refreshTokens,
                                   LoginFailureWatch failureWatch, Clock clock) {
        this.users = users;
        this.passwordHasher = passwordHasher;
        this.sessions = sessions;
        this.accountTokens = accountTokens;
        this.lockouts = lockouts;
        this.refreshTokens = refreshTokens;
        this.failureWatch = failureWatch;
        this.clock = clock;
        this.dummyHash = passwordHasher.hash("Dummy-password-1");
    }

    @Transactional
    public LoginResponse register(String fullName, String email, String password) {
        String name = fullName == null ? null : fullName.trim();
        if (name == null || name.isEmpty() || name.length() > MAX_NAME) {
            throw new IllegalArgumentException("Full name is required");
        }
        PasswordPolicy.check(password);
        if (users.findByEmail(normalize(email)).isPresent()) {
            throw AccountRuleViolation.emailAlreadyRegistered();
        }
        UserResponse user;
        try {
            user = users.registerLocalCandidate(name, normalize(email), passwordHasher.hash(password));
        } catch (ConflictException ex) {
            throw AccountRuleViolation.emailAlreadyRegistered();
        }
        accountTokens.sendEmailVerification(user);
        return new LoginResponse(user, sessions.open(user), true);
    }

    /** UC-01.9; noRollbackFor so failed attempts are counted even though the login fails. */
    @Transactional(noRollbackFor = AuthenticationFailedException.class)
    public LoginResponse login(String email, String password, String ipAddress) {
        try {
            return login(email, password);
        } catch (AuthenticationFailedException ex) {
            failureWatch.failed(ipAddress);
            throw ex;
        }
    }

    private LoginResponse login(String email, String password) {
        Optional<LocalCredentials> credentials = email == null ? Optional.empty()
                : users.findLocalCredentials(normalize(email));
        if (credentials.isEmpty() || password == null) {
            passwordHasher.matches(password == null ? "" : password, dummyHash);
            throw new AuthenticationFailedException(INVALID);
        }
        Long userId = credentials.get().userId();
        Instant now = clock.instant();
        LoginLockout lockout = lockouts.findByUserId(userId);
        if (lockout.isLocked(now)) {
            throw locked(lockout, now);
        }
        if (!passwordHasher.matches(password, credentials.get().passwordHash())) {
            boolean lockedNow = lockout.recordFailure(now);
            lockouts.save(lockout);
            if (lockedNow) {
                log.warn("Account {} locked after {} failed logins", userId, LoginLockout.MAX_FAILURES);
                throw locked(lockout, now);
            }
            throw new AuthenticationFailedException(INVALID);
        }
        UserResponse user = users.findById(userId).orElseThrow(() -> new AuthenticationFailedException(INVALID));
        if (!Roles.CANDIDATE.equals(user.role())) {
            throw new AuthenticationFailedException("Please sign in with your company account");
        }
        if (lockout.getFailedAttempts() > 0 || lockout.getLockedUntil() != null) {
            lockout.reset();
            lockouts.save(lockout);
        }
        return new LoginResponse(user, sessions.open(user), false);
    }

    /** UC-01.10: always the same answer, so it does not reveal which emails have an account. */
    @Transactional
    public void requestPasswordReset(String email) {
        if (email == null || email.isBlank()) {
            return;
        }
        users.findLocalCredentials(normalize(email))
                .flatMap(credentials -> users.findById(credentials.userId()))
                .filter(AuthSessionService::isActive)
                .filter(user -> Roles.CANDIDATE.equals(user.role()))
                .ifPresent(accountTokens::sendPasswordReset);
    }

    /** Sets the new password, signs out every session and unlocks the account. */
    @Transactional
    public void resetPassword(String token, String newPassword) {
        PasswordPolicy.check(newPassword);
        Long userId = accountTokens.use(token, AuthTokenPurpose.PASSWORD_RESET);
        String actor = String.valueOf(userId);
        users.changePassword(userId, passwordHasher.hash(newPassword), actor);
        // The reset link reached the inbox: the address is verified too
        users.markEmailVerified(userId, actor);
        refreshTokens.revokeAllActiveByUserId(userId, "PASSWORD_RESET", clock.instant());
        LoginLockout lockout = lockouts.findByUserId(userId);
        lockout.reset();
        lockouts.save(lockout);
    }

    @Transactional
    public UserResponse verifyEmail(String token) {
        Long userId = accountTokens.use(token, AuthTokenPurpose.EMAIL_VERIFICATION);
        users.markEmailVerified(userId, String.valueOf(userId));
        return users.findById(userId).orElseThrow();
    }

    @Transactional
    public void resendVerification(CurrentUser currentUser) {
        UserResponse user = users.findById(currentUser.userId())
                .orElseThrow(() -> new AuthenticationFailedException("User not found"));
        if (!user.emailVerified()) {
            accountTokens.sendEmailVerification(user);
        }
    }

    private static AuthenticationFailedException locked(LoginLockout lockout, Instant now) {
        long minutes = Math.max(1, Duration.between(now, lockout.getLockedUntil()).toMinutes()
                + (Duration.between(now, lockout.getLockedUntil()).toSecondsPart() > 0 ? 1 : 0));
        return new AuthenticationFailedException("Too many failed attempts. Try again in " + minutes + " minutes.");
    }

    private static String normalize(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }
}
