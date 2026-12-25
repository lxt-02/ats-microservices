package com.ats.integration.identity;

import com.ats.shared.exception.ExternalServiceException;
import com.ats.user.application.contract.UserAccountContract;
import com.ats.user.application.response.UserResponse;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.Optional;

/**
 * core-service only reads accounts by id. The rest of the contract (sign-up, credentials) belongs to the Auth
 * module inside identity-service and is deliberately not exposed over HTTP.
 */
class HttpUserAccountClient implements UserAccountContract {

    private final RestClient client;

    HttpUserAccountClient(RestClient client) {
        this.client = client;
    }

    @Override
    public Optional<UserResponse> findById(Long userId) {
        if (userId == null) {
            return Optional.empty();
        }
        try {
            return Optional.ofNullable(client.get()
                    .uri("/internal/users/{id}", userId)
                    .retrieve()
                    .body(UserResponse.class));
        } catch (HttpClientErrorException.NotFound ex) {
            return Optional.empty();
        } catch (RestClientException ex) {
            throw new ExternalServiceException("Identity service is unavailable", ex);
        }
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
