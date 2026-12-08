package com.ats.auth.infrastructure.security;

import com.ats.auth.application.port.out.AccessTokenIssuer;
import com.ats.shared.security.CurrentUser;
import com.ats.shared.security.jwt.JwtProperties;
import com.ats.shared.security.jwt.JwtVerifier;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Issues and verifies ATS access tokens (HS256 JWT). Refresh tokens are opaque and handled by the
 * application layer. Verification lives in ats-common so every service applies the same rules.
 */
@Service
public class JwtTokenService implements AccessTokenIssuer {

    private static final Base64.Encoder BASE64_URL = Base64.getUrlEncoder().withoutPadding();

    private final JwtProperties properties;
    private final ObjectMapper objectMapper;
    private final Clock clock;
    private final JwtVerifier verifier;

    public JwtTokenService(JwtProperties properties, ObjectMapper objectMapper, Clock clock) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.clock = clock;
        this.verifier = new JwtVerifier(properties, objectMapper, clock);
    }

    @Override
    public IssuedAccessToken issue(Long userId, List<String> roles) {
        if (userId == null) {
            throw new IllegalArgumentException("User id is required");
        }
        Instant issuedAt = clock.instant();
        long ttlSeconds = properties.getAccessTokenTtlSeconds();

        Map<String, Object> header = new LinkedHashMap<>();
        header.put("alg", "HS256");
        header.put("typ", "JWT");

        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("iss", properties.getIssuer());
        claims.put("sub", userId.toString());
        claims.put("roles", roles == null ? List.of() : List.copyOf(roles));
        claims.put("typ", JwtVerifier.ACCESS_TYPE);
        claims.put("jti", UUID.randomUUID().toString());
        claims.put("iat", issuedAt.getEpochSecond());
        claims.put("exp", issuedAt.plusSeconds(ttlSeconds).getEpochSecond());

        String signingInput = base64UrlJson(header) + "." + base64UrlJson(claims);
        return new IssuedAccessToken(signingInput + "." + verifier.sign(signingInput), ttlSeconds);
    }

    /** Same check as the other services run; see {@link JwtVerifier}. */
    public CurrentUser verifyAccessToken(String token) {
        return verifier.verifyAccessToken(token);
    }

    private String base64UrlJson(Map<String, Object> value) {
        return BASE64_URL.encodeToString(objectMapper.writeValueAsBytes(value));
    }
}
