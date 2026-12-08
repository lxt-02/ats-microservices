package com.ats.auth.application.service;

import com.ats.auth.application.port.out.GoogleIdentityProvider.GoogleIdentity;
import com.ats.auth.application.response.GoogleLoginResponse;
import com.ats.auth.application.response.LoginResponse;
import org.springframework.stereotype.Service;


/** Google sign-in: delegates to {@link ExternalAccountService}. */
@Service
public class GoogleAccountService {

    static final String GOOGLE = "GOOGLE";
    private static final String SYSTEM_ACTOR = "google-oauth";

    private final ExternalAccountService externalAccounts;

    public GoogleAccountService(ExternalAccountService externalAccounts) {
        this.externalAccounts = externalAccounts;
    }

    public GoogleLoginResponse signIn(GoogleIdentity identity) {
        LoginResponse login = externalAccounts.signIn(GOOGLE, identity.subject(), identity.email(),
                identity.displayName(), SYSTEM_ACTOR);
        return new GoogleLoginResponse(login.user(), login.tokens(), login.newUser());
    }
}
