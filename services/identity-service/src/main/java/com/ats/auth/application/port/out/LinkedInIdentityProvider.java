package com.ats.auth.application.port.out;

import java.net.URI;

/** "Sign In with LinkedIn using OpenID Connect" (UC-01.8). */
public interface LinkedInIdentityProvider {

    String resolveRedirectUri(String requestedRedirectUri);

    URI buildAuthorizationUri(String state, String redirectUri);

    /** Exchanges the code and reads the member's OpenID userinfo; the email must be verified by LinkedIn. */
    ExternalIdentity exchangeAuthorizationCode(String code, String redirectUri);

    record ExternalIdentity(String subject, String email, String name) {

        public String displayName() {
            return name == null || name.isBlank() ? email : name.trim();
        }
    }
}
