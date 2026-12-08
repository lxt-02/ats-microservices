package com.ats.auth.application.usecase;

import com.ats.auth.application.port.out.LinkedInIdentityProvider;
import com.ats.auth.application.port.out.LinkedInIdentityProvider.ExternalIdentity;
import com.ats.auth.application.response.LoginResponse;
import com.ats.auth.application.service.ExternalAccountService;
import com.ats.shared.exception.AuthenticationFailedException;
import com.ats.shared.security.SecureTokens;
import org.springframework.stereotype.Service;

import java.net.URI;

/**
 * UC-01.8 Login via LinkedIn (OpenID Connect, authorization code). Step 1 builds the consent URL with a random
 * state kept in an HttpOnly cookie; step 2 checks the state, exchanges the code and signs the candidate in.
 * Not transactional: LinkedIn is called first, only {@link ExternalAccountService} holds a transaction.
 */
@Service
public class LinkedInLoginUseCase {

    public static final String PROVIDER = "LINKEDIN";
    private static final int STATE_BYTES = 32;

    private final LinkedInIdentityProvider linkedIn;
    private final ExternalAccountService externalAccounts;

    public LinkedInLoginUseCase(LinkedInIdentityProvider linkedIn, ExternalAccountService externalAccounts) {
        this.linkedIn = linkedIn;
        this.externalAccounts = externalAccounts;
    }

    public Authorization start(String requestedRedirectUri) {
        String redirectUri = linkedIn.resolveRedirectUri(requestedRedirectUri);
        String state = SecureTokens.randomUrlSafe(STATE_BYTES);
        return new Authorization(linkedIn.buildAuthorizationUri(state, redirectUri), state, redirectUri);
    }

    public LoginResponse complete(String code, String returnedState, String expectedState, String redirectUri) {
        if (code == null || code.isBlank()) {
            throw new AuthenticationFailedException("Authorization code is required");
        }
        if (!SecureTokens.constantTimeEquals(returnedState, expectedState)) {
            throw new AuthenticationFailedException("OAuth state is invalid or the login session has expired");
        }
        ExternalIdentity identity = linkedIn.exchangeAuthorizationCode(code, linkedIn.resolveRedirectUri(redirectUri));
        return externalAccounts.signIn(PROVIDER, identity.subject(), identity.email(), identity.displayName(),
                "linkedin-oauth");
    }

    public record Authorization(URI authorizationUri, String state, String redirectUri) {
    }
}
