package com.ats.support;

import com.ats.shared.security.jwt.JwtVerifier;
import com.sun.net.httpserver.HttpServer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Base of the tests that call core-service over real HTTP: real JWT check, identity-service replaced by a stub.
 * All subclasses share one application context, so the stub runs until the JVM ends.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public abstract class CoreApiTest {

    protected static final long RECRUITER = 11;
    protected static final long MANAGER = 12;
    private static final String INTERNAL_TOKEN = "test-internal-token";
    private static final HttpServer IDENTITY = startIdentityStub();

    @Autowired
    private JwtVerifier jwt;

    @Value("${local.server.port}")
    protected int port;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("ats.identity.url", () -> "http://localhost:" + IDENTITY.getAddress().getPort());
        registry.add("ats.internal.token", () -> INTERNAL_TOKEN);
    }

    protected static void expect(HttpResponse<String> response, String status) {
        assertEquals(200, response.statusCode(), response.body());
        assertTrue(response.body().contains("\"status\":\"" + status + "\""), response.body());
    }

    protected HttpResponse<String> send(String method, String path, String token, String json) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .method(method, json == null ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(json))
                .header("Content-Type", "application/json");
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        try (HttpClient client = HttpClient.newHttpClient()) {
            return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
        }
    }

    protected String token(long userId, String role) {
        String claims = "{\"iss\":\"ats-auth-service\",\"sub\":\"%d\",\"roles\":[\"%s\"],\"typ\":\"access\",\"exp\":%d}"
                .formatted(userId, role, Instant.now().plusSeconds(600).getEpochSecond());
        String input = encode("{\"alg\":\"HS256\",\"typ\":\"JWT\"}") + "." + encode(claims);
        return input + "." + jwt.sign(input);
    }

    private static String encode(String value) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }

    private static HttpServer startIdentityStub() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            server.createContext("/internal/", exchange -> {
                String path = exchange.getRequestURI().getPath();
                String body = null;
                if (path.equals("/internal/departments/names")) {
                    body = "{\"1\":\"Engineering\"}";
                } else if (path.equals("/internal/users/" + MANAGER)) {
                    body = "{\"id\":12,\"fullName\":\"Test Manager\",\"role\":\"HIRING_MANAGER\","
                            + "\"status\":\"ACTIVE\",\"emailVerified\":true}";
                }
                int status = !INTERNAL_TOKEN.equals(exchange.getRequestHeaders().getFirst("X-Internal-Token")) ? 401
                        : body == null ? 404 : 200;
                byte[] bytes = status == 200 ? body.getBytes(StandardCharsets.UTF_8) : new byte[0];
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.sendResponseHeaders(status, bytes.length == 0 ? -1 : bytes.length);
                exchange.getResponseBody().write(bytes);
                exchange.close();
            });
            server.start();
            return server;
        } catch (IOException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
