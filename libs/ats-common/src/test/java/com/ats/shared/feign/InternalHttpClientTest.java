package com.ats.shared.feign;

import com.ats.shared.exception.ExternalServiceException;
import feign.Client;
import feign.Request;
import feign.RequestTemplate;
import feign.Response;
import feign.Target;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker.State;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

class InternalHttpClientTest {

    private static final int BROKEN = 0;

    private final AtomicInteger calls = new AtomicInteger();
    private final CircuitBreakerRegistry breakers = CircuitBreakerRegistry.of(CircuitBreakerConfig.custom()
            .slidingWindowSize(4).minimumNumberOfCalls(4).waitDurationInOpenState(Duration.ofMillis(200))
            .permittedNumberOfCallsInHalfOpenState(2).build());
    private int answer = 200;
    private final InternalHttpClient client = new InternalHttpClient(this::answer, breakers);

    @Test
    void aBrokenServiceIsLeftAloneUntilItIsBack() throws Exception {
        answer = BROKEN;
        for (int i = 0; i < 4; i++) {
            assertThrows(ExternalServiceException.class, () -> call("core-service"));
        }
        ExternalServiceException refused = assertThrows(ExternalServiceException.class, () -> call("core-service"));
        assertInstanceOf(CallNotPermittedException.class, refused.getCause());
        assertEquals(4, calls.get(), "an open breaker does not call the service");

        answer = 200;
        assertEquals(200, call("identity-service").status(), "every service has its own breaker");
        Thread.sleep(250);
        call("core-service");
        call("core-service");
        assertEquals(State.CLOSED, breakers.circuitBreaker("core-service").getState());
    }

    @Test
    void onlyServerErrorsCountAsFailures() {
        answer = 404;
        for (int i = 0; i < 8; i++) {
            call("core-service");
        }
        assertEquals(State.CLOSED, breakers.circuitBreaker("core-service").getState());
        answer = 503;
        call("core-service");
        call("core-service");
        assertEquals(State.OPEN, breakers.circuitBreaker("core-service").getState());
    }

    private Response call(String service) {
        RequestTemplate template = new RequestTemplate();
        template.feignTarget(new Target.HardCodedTarget<>(Client.class, service, "http://" + service));
        return client.execute(Request.create(Request.HttpMethod.GET, "http://" + service, Map.of(), null, template),
                new Request.Options());
    }

    private Response answer(Request request, Request.Options options) throws IOException {
        calls.incrementAndGet();
        if (answer == BROKEN) {
            throw new IOException("Connection refused");
        }
        return Response.builder().status(answer).request(request).headers(Map.of()).build();
    }
}
