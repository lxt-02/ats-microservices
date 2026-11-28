package com.ats.auth.application.service;

import com.ats.auth.application.event.EmailVerificationRequestedEvent;
import com.ats.auth.application.event.PasswordResetRequestedEvent;
import com.ats.auth.domain.aggregate.AuthToken;
import com.ats.auth.domain.enums.AuthTokenPurpose;
import com.ats.auth.domain.repository.AuthTokenRepository;
import com.ats.shared.security.SecureTokens;
import com.ats.user.application.response.UserResponse;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/** Issues one-time email links (the previous unused link of the same kind stops working) and asks for the email. */
@Service
public class AccountTokenService {

    public static final Duration RESET_TTL = Duration.ofMinutes(30);
    public static final Duration VERIFICATION_TTL = Duration.ofHours(48);
    private static final int TOKEN_BYTES = 32;

    private final AuthTokenRepository tokenRepository;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public AccountTokenService(AuthTokenRepository tokenRepository, ApplicationEventPublisher events, Clock clock) {
        this.tokenRepository = tokenRepository;
        this.events = events;
        this.clock = clock;
    }

    public void sendPasswordReset(UserResponse user) {
        Issued issued = issue(user.id(), AuthTokenPurpose.PASSWORD_RESET, RESET_TTL);
        events.publishEvent(new PasswordResetRequestedEvent(user.id(), user.email(), user.fullName(), issued.raw(),
                issued.expiresAt()));
    }

    public void sendEmailVerification(UserResponse user) {
        Issued issued = issue(user.id(), AuthTokenPurpose.EMAIL_VERIFICATION, VERIFICATION_TTL);
        events.publishEvent(new EmailVerificationRequestedEvent(user.id(), user.email(), user.fullName(),
                issued.raw(), issued.expiresAt()));
    }

    /** Consumes a link; returns the user it belongs to. */
    public Long use(String rawToken, AuthTokenPurpose purpose) {
        if (rawToken == null || rawToken.isBlank() || rawToken.length() > 200) {
            throw com.ats.auth.domain.exception.AccountRuleViolation.invalidLink();
        }
        AuthToken token = tokenRepository.findByHash(SecureTokens.sha256Hex(rawToken))
                .orElseThrow(com.ats.auth.domain.exception.AccountRuleViolation::invalidLink);
        token.use(purpose, clock.instant());
        tokenRepository.save(token);
        return token.getUserId();
    }

    private Issued issue(Long userId, AuthTokenPurpose purpose, Duration ttl) {
        Instant now = clock.instant();
        tokenRepository.invalidateOpen(userId, purpose, now);
        String raw = SecureTokens.randomUrlSafe(TOKEN_BYTES);
        AuthToken token = tokenRepository.save(AuthToken.issue(userId, purpose, SecureTokens.sha256Hex(raw), ttl, now));
        return new Issued(raw, token.getExpiresAt());
    }

    private record Issued(String raw, Instant expiresAt) {
    }
}
