package com.ats.auth.application.usecase;

import com.ats.auth.application.command.UpdateSsoConfigurationCommand;
import com.ats.auth.application.port.out.EnterpriseIdentityProvider;
import com.ats.auth.application.response.SsoConfigurationResponse;
import com.ats.auth.application.service.SsoConfigurationLoader;
import com.ats.auth.domain.aggregate.SsoConfiguration;
import com.ats.auth.domain.repository.SsoConfigurationRepository;
import org.springframework.stereotype.Service;

@Service
public class UpdateSsoConfigurationUseCase {

    private final SsoConfigurationRepository ssoConfigurationRepository;
    private final SsoConfigurationLoader ssoConfigurationLoader;
    private final EnterpriseIdentityProvider identityProvider;

    public UpdateSsoConfigurationUseCase(SsoConfigurationRepository ssoConfigurationRepository,
                                         SsoConfigurationLoader ssoConfigurationLoader,
                                         EnterpriseIdentityProvider identityProvider) {
        this.ssoConfigurationRepository = ssoConfigurationRepository;
        this.ssoConfigurationLoader = ssoConfigurationLoader;
        this.identityProvider = identityProvider;
    }

    public SsoConfigurationResponse execute(UpdateSsoConfigurationCommand command, String actor) {
        SsoConfiguration configuration = ssoConfigurationLoader.load(command.id());
        configuration.updateClient(command.clientId(), command.clientSecretRef(), actor);
        configuration.updateIssuer(command.issuerUri(), actor);
        configuration.updateRedirectAndScopes(command.redirectUri(), command.scopes(), actor);
        identityProvider.validate(configuration);
        return SsoConfigurationResponse.from(ssoConfigurationRepository.save(configuration));
    }
}
