package com.ats.gateway;

import org.springframework.cloud.gateway.config.HttpClientCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/** A container that is created again has a new address. Docker says an address is good for 10 minutes; here it is 10 s. */
@Configuration(proxyBeanMethods = false)
public class ServiceAddresses {

    private static final Duration MAX_AGE = Duration.ofSeconds(10);

    @Bean
    HttpClientCustomizer freshAddresses() {
        return client -> client.resolver(dns -> dns.cacheMaxTimeToLive(MAX_AGE)
                .cacheNegativeTimeToLive(Duration.ofSeconds(1)));
    }
}
