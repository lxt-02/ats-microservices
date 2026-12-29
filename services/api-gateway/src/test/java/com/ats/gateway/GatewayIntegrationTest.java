package com.ats.gateway;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.cloud.gateway.filter.ratelimit.RateLimiter;
import org.springframework.cloud.gateway.filter.ratelimit.RedisRateLimiter;
import org.springframework.http.HttpMethod;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;
import reactor.netty.DisposableServer;
import reactor.netty.http.server.HttpServer;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/** The routes in front of three small servers that answer with what they have received. There is no Redis here. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "management.server.port=0", "spring.data.redis.port=1",
        "ats.gateway.partner-api-keys=jobboard=partner-key-with-24-characters"})
@ExtendWith(OutputCaptureExtension.class)
class GatewayIntegrationTest {

    private static final String APPLY = "/api/v1/public/jobs/7/applications";
    private static final DisposableServer IDENTITY = service("identity");
    private static final DisposableServer CORE = service("core");
    private static final DisposableServer STOPPED = service("notification");

    @LocalServerPort
    private int port;
    @MockitoSpyBean
    private RedisRateLimiter limiter;

    @DynamicPropertySource
    static void services(DynamicPropertyRegistry registry) {
        STOPPED.disposeNow();
        registry.add("ATS_IDENTITY_URL", () -> "http://localhost:" + IDENTITY.port());
        registry.add("ATS_CORE_URL", () -> "http://localhost:" + CORE.port());
        registry.add("ATS_NOTIFICATION_URL", () -> "http://localhost:" + STOPPED.port());
    }

    @AfterAll
    static void stop() {
        IDENTITY.disposeNow();
        CORE.disposeNow();
    }

    @Test
    void eachPathGoesToItsServiceAndInternalOnesNowhere() {
        assertTrue(answer("/api/v1/auth/login").startsWith("identity /api/v1/auth/login"));
        assertTrue(answer("/api/v1/users").startsWith("identity"));
        assertTrue(answer("/api/v1/jobs?q=a%20b").startsWith("core /api/v1/jobs?q=a%20b"));
        assertTrue(answer("/swagger-ui/index.html").startsWith("core"));
        for (String path : new String[] {"/internal/users/1", "/actuator/prometheus", "/"}) {
            client().get().uri(path).exchange().expectStatus().isNotFound()
                    .expectBody().json("{\"result\":\"NG\",\"code\":404,\"message\":\"Not found\"}");
        }
    }

    @Test
    void aStoppedServiceIsReportedInTheUsualEnvelope() {
        client().get().uri("/api/v1/notifications").exchange().expectStatus().isEqualTo(503)
                .expectBody().jsonPath("$.result").isEqualTo("NG").jsonPath("$.code").isEqualTo(503);
    }

    @Test
    void whoReachesTheLimitLearnsWhenToTryAgain() {
        doReturn(Mono.just(new RateLimiter.Response(false, Map.of("X-RateLimit-Remaining", "3",
                "X-RateLimit-Requested-Tokens", "12", "X-RateLimit-Burst-Capacity", "60",
                "X-RateLimit-Replenish-Rate", "1")))).when(limiter).isAllowed(eq("applications"), anyString());

        client().post().uri(APPLY).exchange().expectStatus().isEqualTo(429)
                .expectHeader().valueEquals("Retry-After", "9")
                .expectHeader().valueEquals("X-RateLimit-Remaining", "3")
                .expectBody().jsonPath("$.result").isEqualTo("NG").jsonPath("$.code").isEqualTo(429)
                .jsonPath("$.message").value(message -> assertTrue(message.toString().contains("several applications")))
                .jsonPath("$.data.retryAfterSeconds").isEqualTo(9);

        // A partner has a bucket of its own
        client().post().uri(APPLY).header("X-API-Key", "partner-key-with-24-characters").exchange()
                .expectStatus().isOk();
        verify(limiter).isAllowed("partner-applications", "partner:jobboard");
    }

    @Test
    void withoutRedisRequestsGoThrough() {
        client().post().uri(APPLY).exchange().expectStatus().isOk();
        verify(limiter).isAllowed(eq("applications"), eq("ip:127.0.0.1"));
        answer("/api/v1/jobs");
        verify(limiter, never()).isAllowed(eq("core-service"), anyString());
    }

    @Test
    void theServicesSeeTheRealAddressAndTheCorrelationId() {
        String received = client().get().uri("/api/v1/jobs").header("X-Forwarded-For", "198.51.100.1")
                .header("X-Forwarded-Host", "evil.example").header("Forwarded", "for=198.51.100.1")
                .header("X-Correlation-Id", "test-correlation-1").exchange()
                .expectHeader().valueEquals("X-Correlation-Id", "test-correlation-1")
                .expectBody(String.class).returnResult().getResponseBody();

        assertTrue(received.contains("for=127.0.0.1 host=localhost:" + port + " proto=http id=test-correlation-1"),
                received);
        assertFalse(received.contains("evil") || received.contains("198.51.100.1"), received);
    }

    @Test
    void oneTimeLinksAreNotLogged(CapturedOutput output) {
        answer("/api/v1/public/offers/secret-token-of-the-link");

        assertTrue(output.getOut().contains("GET /api/v1/public/offers/*** 200"), output.getOut());
        assertFalse(output.getOut().contains("secret-token"));
    }

    private String answer(String path) {
        return client().method(HttpMethod.GET).uri(java.net.URI.create("http://localhost:" + port + path)).exchange()
                .expectStatus().isOk().expectBody(String.class).returnResult().getResponseBody();
    }

    private WebTestClient client() {
        return WebTestClient.bindToServer().baseUrl("http://localhost:" + port).build();
    }

    private static DisposableServer service(String name) {
        return HttpServer.create().port(0).handle((request, response) -> response.sendString(Mono.just(
                name + " " + request.uri()
                        + " for=" + String.join(",", request.requestHeaders().getAll("X-Forwarded-For"))
                        + " host=" + request.requestHeaders().get("X-Forwarded-Host")
                        + " proto=" + request.requestHeaders().get("X-Forwarded-Proto")
                        + " id=" + request.requestHeaders().get("X-Correlation-Id")
                        + " forwarded=" + request.requestHeaders().get("Forwarded")))).bindNow();
    }
}
