package com.ats.auth.application.service;

import com.ats.auth.application.port.out.EnterpriseIdentityProvider.EnterpriseIdentity;
import com.ats.auth.application.response.LoginResponse;
import com.ats.shared.security.Roles;
import com.ats.user.application.contract.UserAccountContract;
import com.ats.user.application.response.UserResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Signs internal users in after the company's identity provider has checked who they are. The provider does not create
 * accounts: an admin gives access and the role (UC-04.2), and the account is linked by its email on the first sign-in.
 */
@Service
public class StaffAccountService {

    private static final String ACTOR = "sso";

    private final UserAccountContract userAccounts;
    private final AuthSessionService sessions;

    public StaffAccountService(UserAccountContract userAccounts, AuthSessionService sessions) {
        this.userAccounts = userAccounts;
        this.sessions = sessions;
    }

    @Transactional
    public LoginResponse signIn(String provider, EnterpriseIdentity identity) {
        UserResponse user = userAccounts.findByExternalIdentity(provider, identity.subject())
                .or(() -> userAccounts.findByEmail(identity.email()))
                .filter(found -> !Roles.CANDIDATE.equals(found.role()) && AuthSessionService.isActive(found))
                .orElseThrow(StaffAccountService::denied);
        boolean sameProvider = provider.equals(user.authProvider());
        if (sameProvider && user.externalSubjectId() != null
                && !identity.subject().equals(user.externalSubjectId())) {
            // Linked to somebody else at the provider, e.g. a new employee with a reused address
            throw denied();
        }
        if (canLink(user, sameProvider)) {
            user = userAccounts.linkExternalIdentity(user.id(), provider, identity.subject(), ACTOR);
        }
        return new LoginResponse(user, sessions.open(user), false);
    }

    /** An account with a password or of another provider stays as it is and is found by its email. */
    private boolean canLink(UserResponse user, boolean sameProvider) {
        return sameProvider ? user.externalSubjectId() == null
                : "LOCAL".equals(user.authProvider()) && userAccounts.findLocalCredentials(user.email()).isEmpty();
    }

    /** UC-00.1, 5a. */
    private static AccessDeniedException denied() {
        return new AccessDeniedException("Access Denied. Please ask an administrator for access to the ATS.");
    }
}
