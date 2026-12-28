package com.ats.auth.application.usecase;

import com.ats.auth.application.port.out.EnterpriseIdentityProvider;
import com.ats.auth.application.port.out.EnterpriseIdentityProvider.SignIn;
import com.ats.auth.application.response.LoginResponse;
import com.ats.auth.application.response.SsoOptionResponse;
import com.ats.auth.application.service.SsoConfigurationLoader;
import com.ats.auth.application.service.StaffAccountService;
import com.ats.auth.domain.aggregate.SsoConfiguration;
import com.ats.auth.domain.repository.SsoConfigurationRepository;
import com.ats.shared.exception.AuthenticationFailedException;
import com.ats.shared.exception.ResourceNotFoundException;
import com.ats.shared.security.SecureTokens;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.util.List;

/**
 * UC-00.1 Login via Enterprise SSO. Deliberately not transactional: the identity provider is called first, only
 * {@link StaffAccountService} holds a transaction.
 */
@Service
public class StaffLoginUseCase {

    private static final int RANDOM_BYTES = 32;

    private final SsoConfigurationRepository repository;
    private final SsoConfigurationLoader loader;
    private final EnterpriseIdentityProvider identityProvider;
    private final StaffAccountService accounts;
    private final String defaultRedirectUri;

    public StaffLoginUseCase(SsoConfigurationRepository repository, SsoConfigurationLoader loader,
                             EnterpriseIdentityProvider identityProvider, StaffAccountService accounts,
                             @Value("${ats.sso.redirect-uri}") String defaultRedirectUri) {
        this.repository = repository;
        this.loader = loader;
        this.identityProvider = identityProvider;
        this.accounts = accounts;
        this.defaultRedirectUri = defaultRedirectUri;
    }

    /** The buttons of the sign-in page. */
    public List<SsoOptionResponse> options() {
        return repository.findAllActive().stream()
                .map(configuration -> new SsoOptionResponse(configuration.getId(), configuration.getProviderType()))
                .toList();
    }

    public Started start(Long configurationId) {
        SsoConfiguration configuration = active(configurationId);
        SignIn signIn = new SignIn(SecureTokens.randomUrlSafe(RANDOM_BYTES), SecureTokens.randomUrlSafe(RANDOM_BYTES),
                SecureTokens.randomUrlSafe(RANDOM_BYTES), configuration.getRedirectUri() == null ? defaultRedirectUri
                : configuration.getRedirectUri());
        return new Started(configurationId, signIn, identityProvider.authorizationUri(configuration, signIn));
    }

    public LoginResponse complete(Long configurationId, SignIn signIn, String code, String returnedState) {
        if (!SecureTokens.constantTimeEquals(returnedState, signIn.state())) {
            throw new AuthenticationFailedException("The sign-in has expired, please try again");
        }
        if (code == null || code.isBlank()) {
            throw new AuthenticationFailedException("Authorization code is required");
        }
        SsoConfiguration configuration = active(configurationId);
        return accounts.signIn(configuration.getProviderType().name(),
                identityProvider.exchange(configuration, signIn, code));
    }

    private SsoConfiguration active(Long id) {
        SsoConfiguration configuration = loader.load(id);
        if (!configuration.isActive()) {
            throw new ResourceNotFoundException("SSO configuration not found: " + id);
        }
        return configuration;
    }

    public record Started(Long configurationId, SignIn signIn, URI authorizationUri) {
    }
}
