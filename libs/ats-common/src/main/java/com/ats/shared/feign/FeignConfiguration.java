package com.ats.shared.feign;

import com.ats.shared.web.CorrelationId;
import com.ats.shared.web.InternalApiInterceptor;
import feign.Client;
import feign.RequestInterceptor;
import feign.codec.ErrorDecoder;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.ObjectMapper;

/**
 * What every {@code @FeignClient} has in common. All of them call {@code /internal/**} of another ATS service: calls to
 * other systems must not use Feign, they would get the internal token.
 */
@Configuration(proxyBeanMethods = false)
public class FeignConfiguration {

    @Bean
    RequestInterceptor internalTokenPropagation(@Value("${ats.internal.token:}") String token) {
        return request -> request.header(InternalApiInterceptor.HEADER, token);
    }

    /** NFR-QA-11: the other service logs the same id. */
    @Bean
    RequestInterceptor correlationIdPropagation() {
        return request -> request.header(CorrelationId.HEADER, CorrelationId.currentOrNew());
    }

    @Bean
    RequestInterceptor accessTokenPropagation() {
        return new AccessTokenPropagation();
    }

    @Bean
    ErrorDecoder internalApiErrors(ObjectMapper json) {
        return new InternalApiErrorDecoder(json);
    }

    @Bean
    Client internalHttpClient(CircuitBreakerRegistry breakers) {
        return new InternalHttpClient(new Client.Default(null, null), breakers);
    }
}
