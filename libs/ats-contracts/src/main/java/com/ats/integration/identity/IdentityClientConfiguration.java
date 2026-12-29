package com.ats.integration.identity;

import com.ats.shared.feign.Found;
import com.ats.shared.security.access.AccessGrantsLoader;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** HTTP implementations of the contracts identity-service owns, for the services that set {@code ats.identity.url}. */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty("ats.identity.url")
@EnableFeignClients(clients = IdentityApi.class)
public class IdentityClientConfiguration {

    @Bean
    HttpDepartmentDirectory departmentDirectory(IdentityApi identity) {
        return new HttpDepartmentDirectory(identity);
    }

    @Bean
    HttpUserAccountClient userAccountContract(IdentityApi identity) {
        return new HttpUserAccountClient(identity);
    }

    @Bean
    AccessGrantsLoader accessGrantsLoader(IdentityApi identity) {
        return userId -> Found.in(() -> identity.findGrants(userId));
    }
}
