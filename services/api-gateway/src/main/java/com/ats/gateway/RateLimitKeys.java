package com.ats.gateway;

import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import reactor.core.publisher.Mono;

/**
 * Whose token bucket a request takes from. The buckets are in Redis ({@code request_rate_limiter.{route.key}.tokens}), so
 * several gateways share them. Without Redis the requests go through.
 */
@Configuration(proxyBeanMethods = false)
public class RateLimitKeys {

    /**
     * A partner, else the signed-in user, else the address. Colleagues behind one address who have signed in do not use
     * up each other's requests.
     */
    @Bean
    @Primary
    KeyResolver callerKey(Callers callers) {
        return exchange -> Mono.fromSupplier(() -> callers.partner(exchange).map(name -> "partner:" + name)
                .or(() -> callers.userId(exchange).map(id -> "user:" + id))
                .orElseGet(() -> "ip:" + callers.address(exchange)));
    }

    /** NFR-SEC-09: guessing one-time links is limited per address, whoever is signed in. */
    @Bean
    KeyResolver addressKey(Callers callers) {
        return exchange -> Mono.fromSupplier(() -> "ip:" + callers.address(exchange));
    }
}
