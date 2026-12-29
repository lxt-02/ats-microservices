package com.ats.shared.feign;

import com.ats.shared.exception.ExternalServiceException;
import feign.Client;
import feign.Request;
import feign.Response;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;

import java.io.IOException;

/**
 * Sends the Feign calls through a circuit breaker per service. When a service keeps failing or is very slow, further
 * calls are refused at once for a while: no thread waits for the timeout, and the service gets time to recover. Only
 * missing answers and 5xx count as failures; 404, 403 and 409 are answers of a healthy service.
 */
class InternalHttpClient implements Client {

    private final Client http;
    private final CircuitBreakerRegistry breakers;

    InternalHttpClient(Client http, CircuitBreakerRegistry breakers) {
        this.http = http;
        this.breakers = breakers;
    }

    @Override
    public Response execute(Request request, Request.Options options) {
        String service = request.requestTemplate().feignTarget().name();
        CircuitBreaker breaker = breakers.circuitBreaker(service);
        if (!breaker.tryAcquirePermission()) {
            throw new ExternalServiceException(service + " is temporarily unavailable",
                    CallNotPermittedException.createCallNotPermittedException(breaker));
        }
        long start = breaker.getCurrentTimestamp();
        try {
            Response response = http.execute(request, options);
            if (response.status() >= 500) {
                breaker.onError(breaker.getCurrentTimestamp() - start, breaker.getTimestampUnit(),
                        new IOException("Status " + response.status()));
            } else {
                breaker.onSuccess(breaker.getCurrentTimestamp() - start, breaker.getTimestampUnit());
            }
            return response;
        } catch (IOException ex) {
            breaker.onError(breaker.getCurrentTimestamp() - start, breaker.getTimestampUnit(), ex);
            throw new ExternalServiceException(service + " is unavailable", ex);
        } catch (RuntimeException ex) {
            breaker.releasePermission();
            throw ex;
        }
    }
}
