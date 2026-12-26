package com.ats.candidate.application.service;

import com.ats.shared.exception.ResourceNotFoundException;
import com.ats.shared.security.SecureTokens;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/**
 * NFR-SEC-08: a signed address of a CV that works for 15 minutes without signing in, e.g. for a new browser tab. The
 * right to see the CV is checked when the address is made.
 */
@Component
public class CvLinks {

    static final Duration VALIDITY = Duration.ofMinutes(15);

    private final String secret;
    private final Clock clock;

    public CvLinks(@Value("${ats.security.jwt.secret}") String secret, Clock clock) {
        this.secret = secret;
        this.clock = clock;
    }

    public record Target(Long candidateId, Long cvId) {
    }

    public record Link(String token, Instant expiresAt) {
    }

    public Link create(Long candidateId, Long cvId) {
        Instant expiresAt = Instant.ofEpochSecond(clock.instant().plus(VALIDITY).getEpochSecond());
        String data = candidateId + "." + cvId + "." + expiresAt.getEpochSecond();
        return new Link(data + "." + sign(data), expiresAt);
    }

    public Target read(String token) {
        int end = token.lastIndexOf('.');
        if (end > 0 && token.substring(0, end).matches("\\d{1,18}\\.\\d{1,18}\\.\\d{1,12}")
                && SecureTokens.constantTimeEquals(sign(token.substring(0, end)), token.substring(end + 1))) {
            String[] parts = token.split("\\.");
            if (clock.instant().getEpochSecond() < Long.parseLong(parts[2])) {
                return new Target(Long.valueOf(parts[0]), Long.valueOf(parts[1]));
            }
        }
        throw new ResourceNotFoundException("This link has expired. Please open the CV again.");
    }

    private String sign(String data) {
        return SecureTokens.hmacSha256(secret, "cv:" + data);
    }
}
