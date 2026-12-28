package com.ats.integration.core;

import com.ats.shared.web.InternalApiClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

/** The internal API of core-service, for the services that set {@code ats.core.url}. */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty("ats.core.url")
public class CoreClientConfiguration {

    @Bean
    InternalApiClient coreApi(RestClient.Builder builder, @Value("${ats.core.url}") String url,
                              @Value("${ats.internal.token}") String token) {
        return new InternalApiClient(builder, "Core service", url, token);
    }
}
