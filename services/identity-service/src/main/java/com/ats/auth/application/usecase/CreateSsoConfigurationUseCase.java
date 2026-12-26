package com.ats.auth.application.usecase;

import com.ats.auth.application.command.CreateSsoConfigurationCommand;
import com.ats.auth.application.port.out.EnterpriseIdentityProvider;
import com.ats.auth.application.response.SsoConfigurationResponse;
import com.ats.auth.domain.aggregate.SsoConfiguration;
import com.ats.auth.domain.enums.SsoProviderType;
import com.ats.auth.domain.repository.SsoConfigurationRepository;
import org.springframework.stereotype.Service;

@Service
public class CreateSsoConfigurationUseCase {

    private final SsoConfigurationRepository ssoConfigurationRepository;
    private final EnterpriseIdentityProvider identityProvider;

    public CreateSsoConfigurationUseCase(SsoConfigurationRepository ssoConfigurationRepository,
                                         EnterpriseIdentityProvider identityProvider) {
        this.ssoConfigurationRepository = ssoConfigurationRepository;
        this.identityProvider = identityProvider;
    }

    public SsoConfigurationResponse execute(CreateSsoConfigurationCommand command, String actor) {
        SsoProviderType providerType = command.providerType() == null ? SsoProviderType.GOOGLE : command.providerType();
        SsoConfiguration configuration = SsoConfiguration.create(providerType, command.clientId(),
                command.clientSecretRef(), command.issuerUri(), command.redirectUri(), command.scopes(), actor);
        identityProvider.validate(configuration);
        return SsoConfigurationResponse.from(ssoConfigurationRepository.save(configuration));
    }
}
