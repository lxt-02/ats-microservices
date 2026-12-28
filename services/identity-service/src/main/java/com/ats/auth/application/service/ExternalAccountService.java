package com.ats.auth.application.service;

import com.ats.auth.application.response.LoginResponse;
import com.ats.shared.exception.AuthenticationFailedException;
import com.ats.shared.security.Roles;
import com.ats.user.application.contract.UserAccountContract;
import com.ats.user.application.response.UserResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * Maps an identity verified by an external provider (Google, LinkedIn) to an ATS user — find, link or register a
 * candidate — and opens a session. Runs in one DB transaction, after the provider has been called.
 */
@Service
public class ExternalAccountService {

    /** Google Workspace may be the identity provider of the company; other social accounts are for candidates. */
    private static final String COMPANY_PROVIDER = "GOOGLE";

    private final UserAccountContract userAccounts;
    private final AuthSessionService authSessionService;
    private final boolean autoRegisterCandidates;

    public ExternalAccountService(UserAccountContract userAccounts, AuthSessionService authSessionService,
                                  @Value("${google.oauth.auto-register-candidates:true}") boolean autoRegisterCandidates) {
        this.userAccounts = userAccounts;
        this.authSessionService = authSessionService;
        this.autoRegisterCandidates = autoRegisterCandidates;
    }

    @Transactional
    public LoginResponse signIn(String provider, String subject, String email, String displayName, String actor) {
        Optional<UserResponse> linkedUser = userAccounts.findByExternalIdentity(provider, subject);
        if (linkedUser.isPresent()) {
            return open(linkedUser.get(), false);
        }

        Optional<UserResponse> userWithSameEmail = userAccounts.findByEmail(email);
        if (userWithSameEmail.isPresent()) {
            // A pre-provisioned account (same email, no password) is linked on first login; the provider has
            // verified the email at this point.
            AuthSessionService.ensureActive(userWithSameEmail.get());
            if (!Roles.CANDIDATE.equals(userWithSameEmail.get().role()) && !COMPANY_PROVIDER.equals(provider)) {
                throw new AuthenticationFailedException("Please sign in with your company account");
            }
            return open(userAccounts.linkExternalIdentity(userWithSameEmail.get().id(), provider, subject, actor),
                    false);
        }

        if (!autoRegisterCandidates) {
            throw new AuthenticationFailedException("No ATS account is associated with this " + provider + " account");
        }
        return open(userAccounts.registerExternalCandidate(displayName, email, provider, subject, actor), true);
    }

    private LoginResponse open(UserResponse user, boolean newUser) {
        return new LoginResponse(user, authSessionService.open(user), newUser);
    }
}
