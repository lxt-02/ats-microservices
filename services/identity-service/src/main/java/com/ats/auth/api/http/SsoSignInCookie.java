package com.ats.auth.api.http;

import com.ats.auth.application.port.out.EnterpriseIdentityProvider.SignIn;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.Optional;

/** Binds a company sign-in to the browser that started it: its secrets in a short-lived HttpOnly cookie. */
@Component
public class SsoSignInCookie {

    public static final String NAME = "ATS_SSO";
    private static final String PATH = "/api/v1/auth/sso";
    private static final Duration MAX_AGE = Duration.ofMinutes(10);

    private final boolean secure;

    public SsoSignInCookie(@Value("${ats.security.oauth-state-cookie.secure:true}") boolean secure) {
        this.secure = secure;
    }

    public ResponseCookie create(Long configurationId, SignIn signIn) {
        String redirect = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(signIn.redirectUri().getBytes(StandardCharsets.UTF_8));
        return base(String.join(".", configurationId.toString(), signIn.state(), signIn.nonce(),
                signIn.codeVerifier(), redirect)).maxAge(MAX_AGE).build();
    }

    public ResponseCookie clear() {
        return base("").maxAge(Duration.ZERO).build();
    }

    public Optional<Stored> parse(String value) {
        String[] parts = value == null ? new String[0] : value.split("\\.");
        if (parts.length != 5) {
            return Optional.empty();
        }
        try {
            return Optional.of(new Stored(Long.valueOf(parts[0]), new SignIn(parts[1], parts[2], parts[3],
                    new String(Base64.getUrlDecoder().decode(parts[4]), StandardCharsets.UTF_8))));
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
    }

    private ResponseCookie.ResponseCookieBuilder base(String value) {
        return ResponseCookie.from(NAME, value).httpOnly(true).secure(secure).sameSite("Lax").path(PATH);
    }

    public record Stored(Long configurationId, SignIn signIn) {
    }
}
