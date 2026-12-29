package com.ats.integration.identity;

import com.ats.shared.feign.Found;
import com.ats.user.application.contract.UserAccountContract;
import com.ats.user.application.response.UserResponse;

import java.util.List;
import java.util.Optional;

/**
 * Other services only read accounts: by id, or all active ones with a role. The rest of the contract (sign-up, credentials) belongs to the Auth
 * module inside identity-service and is deliberately not exposed over HTTP.
 */
class HttpUserAccountClient implements UserAccountContract {

    private final IdentityApi identity;

    HttpUserAccountClient(IdentityApi identity) {
        this.identity = identity;
    }

    @Override
    public Optional<UserResponse> findById(Long userId) {
        if (userId == null) {
            return Optional.empty();
        }
        return Found.in(() -> identity.findUser(userId));
    }

    @Override
    public List<UserResponse> findActiveByRole(String role) {
        return identity.findActiveUsers(role);
    }

    @Override
    public Optional<UserResponse> findByEmail(String email) {
        throw notAvailable();
    }

    @Override
    public Optional<UserResponse> findByExternalIdentity(String provider, String subject) {
        throw notAvailable();
    }

    @Override
    public UserResponse registerExternalCandidate(String fullName, String email, String provider, String subject,
                                                  String actor) {
        throw notAvailable();
    }

    @Override
    public UserResponse linkExternalIdentity(Long userId, String provider, String subject, String actor) {
        throw notAvailable();
    }

    @Override
    public UserResponse registerLocalCandidate(String fullName, String email, String passwordHash) {
        throw notAvailable();
    }

    @Override
    public Optional<LocalCredentials> findLocalCredentials(String email) {
        throw notAvailable();
    }

    @Override
    public void changePassword(Long userId, String passwordHash, String actor) {
        throw notAvailable();
    }

    @Override
    public void markEmailVerified(Long userId, String actor) {
        throw notAvailable();
    }

    private static UnsupportedOperationException notAvailable() {
        return new UnsupportedOperationException("Not available outside identity-service");
    }
}
