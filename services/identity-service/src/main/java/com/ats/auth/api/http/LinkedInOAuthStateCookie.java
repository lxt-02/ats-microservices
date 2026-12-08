package com.ats.auth.api.http;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.Optional;

/** Binds a LinkedIn login to the browser that started it: state and redirect URI in a short-lived cookie. */
@Component
public class LinkedInOAuthStateCookie {

    public static final String NAME = "ATS_LINKEDIN_OAUTH";
    private static final String PATH = "/api/v1/auth/linkedin";
    private static final Duration MAX_AGE = Duration.ofMinutes(5);

    private final boolean secure;

    public LinkedInOAuthStateCookie(@Value("${ats.security.oauth-state-cookie.secure:true}") boolean secure) {
        this.secure = secure;
    }

    public ResponseCookie create(String state, String redirectUri) {
        return base(state + "." + Base64.getUrlEncoder().withoutPadding()
                .encodeToString(redirectUri.getBytes(StandardCharsets.UTF_8))).maxAge(MAX_AGE).build();
    }

    public ResponseCookie clear() {
        return base("").maxAge(Duration.ZERO).build();
    }

    public Optional<StoredState> parse(String value) {
        if (value == null || value.isBlank()) {
            return Optional.empty();
        }
        String[] parts = value.split("\\.", 2);
        if (parts.length != 2) {
            return Optional.empty();
        }
        try {
            return Optional.of(new StoredState(parts[0],
                    new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8)));
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
    }

    private ResponseCookie.ResponseCookieBuilder base(String value) {
        return ResponseCookie.from(NAME, value).httpOnly(true).secure(secure).sameSite("Lax").path(PATH);
    }

    public record StoredState(String state, String redirectUri) {
    }
}
