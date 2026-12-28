package com.ats.auth.application;

import com.ats.auth.application.AuthTestFixtures.FakeAccessTokenIssuer;
import com.ats.auth.application.AuthTestFixtures.InMemoryRefreshTokenRepository;
import com.ats.auth.application.AuthTestFixtures.InMemoryUserRepository;
import com.ats.auth.application.port.out.LinkedInIdentityProvider;
import com.ats.auth.application.response.LoginResponse;
import com.ats.auth.application.service.AuthSessionService;
import com.ats.auth.application.service.ExternalAccountService;
import com.ats.auth.application.usecase.LinkedInLoginUseCase;
import com.ats.shared.exception.AuthenticationFailedException;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.time.Clock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LinkedInLoginTest {

    private final InMemoryUserRepository users = new InMemoryUserRepository();
    private int exchanges;

    private final LinkedInIdentityProvider linkedIn = new LinkedInIdentityProvider() {
        @Override
        public String resolveRedirectUri(String requested) {
            if (requested != null && !requested.equals("https://app.dev/cb")) {
                throw new IllegalArgumentException("Redirect URI is not allowed");
            }
            return "https://app.dev/cb";
        }

        @Override
        public URI buildAuthorizationUri(String state, String redirectUri) {
            return URI.create("https://www.linkedin.com/oauth/v2/authorization?state=" + state);
        }

        @Override
        public ExternalIdentity exchangeAuthorizationCode(String code, String redirectUri) {
            exchanges++;
            return new ExternalIdentity("li-123", "member@example.com", "Linked Member");
        }
    };

    private LinkedInLoginUseCase useCase() {
        AuthSessionService sessions = new AuthSessionService(new InMemoryRefreshTokenRepository(),
                new FakeAccessTokenIssuer(), 3600, 1800, Clock.systemUTC());
        return new LinkedInLoginUseCase(linkedIn,
                new ExternalAccountService(AuthTestFixtures.userAccounts(users), sessions, true));
    }

    @Test
    void stateMustMatchBeforeLinkedInIsCalled() {
        LinkedInLoginUseCase.Authorization start = useCase().start(null);
        assertTrue(start.authorizationUri().toString().contains(start.state()));
        assertThrows(AuthenticationFailedException.class,
                () -> useCase().complete("code", "forged", start.state(), start.redirectUri()));
        assertEquals(0, exchanges);
        assertThrows(IllegalArgumentException.class, () -> useCase().start("https://evil.dev"));
    }

    @Test
    void registersThenFindsTheCandidate() {
        LinkedInLoginUseCase.Authorization start = useCase().start(null);
        LoginResponse first = useCase().complete("code", start.state(), start.state(), start.redirectUri());
        assertTrue(first.newUser());
        assertEquals("LINKEDIN", first.user().authProvider());
        assertEquals("CANDIDATE", first.user().role());
        assertTrue(first.user().emailVerified());

        LoginResponse second = useCase().complete("code", start.state(), start.state(), start.redirectUri());
        assertFalse(second.newUser());
        assertEquals(first.user().id(), second.user().id());
    }
}
