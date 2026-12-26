package com.ats.auth.application.port.out;

import com.ats.auth.domain.aggregate.SsoConfiguration;

import java.net.URI;

/** The company's identity provider (OpenID Connect, authorization code with PKCE). */
public interface EnterpriseIdentityProvider {

    /**
     * UC-04.1, step 3.
     *
     * @throws com.ats.shared.exception.RuleViolationException when the provider cannot be used with these settings
     */
    void validate(SsoConfiguration configuration);

    /** The page of the provider where the user signs in. */
    URI authorizationUri(SsoConfiguration configuration, SignIn signIn);

    /** Exchanges the code and checks the ID token: signature, issuer, audience, time and nonce. */
    EnterpriseIdentity exchange(SsoConfiguration configuration, SignIn signIn, String code);

    /** Secrets of one sign-in, kept by the browser that started it. */
    record SignIn(String state, String nonce, String codeVerifier, String redirectUri) {
    }

    record EnterpriseIdentity(String subject, String email) {
    }
}
