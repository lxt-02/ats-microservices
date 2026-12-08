package com.ats.integration.identity;

import com.ats.shared.web.InternalApiInterceptor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.time.Duration;

/** HTTP implementations of the contracts identity-service owns. */
@Configuration(proxyBeanMethods = false)
public class IdentityClientConfiguration {

    @Bean
    RestClient identityRestClient(RestClient.Builder builder,
                                  @Value("${ats.identity.url}") String url,
                                  @Value("${ats.internal.token}") String token) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(2));
        requestFactory.setReadTimeout(Duration.ofSeconds(5));
        return builder.baseUrl(url)
                .requestFactory(requestFactory)
                .defaultHeader(InternalApiInterceptor.HEADER, token)
                .build();
    }

    @Bean
    HttpDepartmentDirectory departmentDirectory(RestClient identityRestClient) {
        return new HttpDepartmentDirectory(identityRestClient);
    }

    @Bean
    HttpUserAccountClient userAccountContract(RestClient identityRestClient) {
        return new HttpUserAccountClient(identityRestClient);
    }
}
