package com.ats.integration.identity;

import com.ats.shared.security.access.AccessGrants;
import com.ats.shared.security.access.AccessGrantsLoader;
import com.ats.shared.web.InternalApiClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

/** HTTP implementations of the contracts identity-service owns, for the services that set {@code ats.identity.url}. */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty("ats.identity.url")
public class IdentityClientConfiguration {

    @Bean
    InternalApiClient identityApi(RestClient.Builder builder, @Value("${ats.identity.url}") String url,
                                  @Value("${ats.internal.token}") String token) {
        return new InternalApiClient(builder, "Identity service", url, token);
    }

    @Bean
    HttpDepartmentDirectory departmentDirectory(InternalApiClient identityApi) {
        return new HttpDepartmentDirectory(identityApi);
    }

    @Bean
    HttpUserAccountClient userAccountContract(InternalApiClient identityApi) {
        return new HttpUserAccountClient(identityApi);
    }

    @Bean
    AccessGrantsLoader accessGrantsLoader(InternalApiClient identityApi) {
        return userId -> identityApi.find(AccessGrants.class, "/internal/users/{id}/grants", userId);
    }
}
