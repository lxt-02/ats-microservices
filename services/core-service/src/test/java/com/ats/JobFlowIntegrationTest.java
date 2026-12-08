package com.ats;

import com.ats.shared.security.jwt.JwtVerifier;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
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
import java.time.LocalDate;
import java.util.Base64;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Job flow over real HTTP: JWT check in core, and identity-service replaced by a stub server. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class JobFlowIntegrationTest {

    private static final long RECRUITER = 11;
    private static final long MANAGER = 12;
    private static final String INTERNAL_TOKEN = "test-internal-token";
    private static final HttpServer IDENTITY = startIdentityStub();

    @Autowired
    private JwtVerifier jwt;

    @Value("${local.server.port}")
    private int port;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("ats.identity.url", () -> "http://localhost:" + IDENTITY.getAddress().getPort());
        registry.add("ats.internal.token", () -> INTERNAL_TOKEN);
    }

    @AfterAll
    static void stopStub() {
        IDENTITY.stop(0);
    }

    @Test
    void createSubmitApprovePublishAndShowOnCareerSite() throws Exception {
        String recruiter = token(RECRUITER, "RECRUITER");
        String manager = token(MANAGER, "HIRING_MANAGER");

        HttpResponse<String> created = send("POST", "/api/v1/jobs", recruiter, """
                {"title":"Java Developer","departmentId":1,"employmentType":"FULL_TIME","location":"Ha Noi",
                 "positionsCount":2,"salaryMin":1000,"salaryMax":2000,"salaryCurrency":"USD",
                 "description":"<p>Build the ATS</p>","hiringManagerId":%d,"deadline":"%s",
                 "priority":"NORMAL","requiresApproval":true}
                """.formatted(MANAGER, LocalDate.now().plusDays(30)));
        assertEquals(201, created.statusCode(), created.body());
        Matcher id = Pattern.compile("\"data\":\\{\"id\":(\\d+)").matcher(created.body());
        assertTrue(id.find(), created.body());
        String job = "/api/v1/jobs/" + id.group(1);

        // Skills are required to submit
        HttpResponse<String> skill = send("POST", "/api/v1/skills", token(1, "ADMIN"),
                "{\"name\":\"Flow Test Skill\",\"category\":\"Backend\"}");
        assertEquals(201, skill.statusCode(), skill.body());
        Matcher skillId = Pattern.compile("\"id\":(\\d+)").matcher(skill.body());
        assertTrue(skillId.find(), skill.body());
        HttpResponse<String> updated = send("PUT", job, recruiter, """
                {"title":"Java Developer","departmentId":1,"employmentType":"FULL_TIME","location":"Ha Noi",
                 "positionsCount":2,"salaryMin":1000,"salaryMax":2000,"salaryCurrency":"USD",
                 "description":"<p>Build the ATS</p>","skillIds":[%s],"hiringManagerId":%d,"deadline":"%s",
                 "priority":"NORMAL","requiresApproval":true}
                """.formatted(skillId.group(1), MANAGER, LocalDate.now().plusDays(30)));
        assertEquals(200, updated.statusCode(), updated.body());

        expect(send("POST", job + "/submit", recruiter, null), "PENDING_APPROVAL");
        expect(send("POST", job + "/approve", manager, null), "DRAFT");
        expect(send("POST", job + "/publish", recruiter, null), "PUBLISHED");

        HttpResponse<String> careerSite = send("GET", "/api/v1/public/jobs", null, null);
        assertEquals(200, careerSite.statusCode(), careerSite.body());
        assertTrue(careerSite.body().contains("Java Developer"), careerSite.body());
        assertTrue(careerSite.body().contains("Engineering"), careerSite.body());
    }

    @Test
    void rejectsMissingForgedAndWrongRoleTokens() throws Exception {
        assertEquals(401, send("GET", "/api/v1/jobs", null, null).statusCode());
        assertEquals(401, send("GET", "/api/v1/jobs", token(RECRUITER, "RECRUITER") + "x", null).statusCode());
        assertEquals(403, send("GET", "/api/v1/jobs", token(99, "CANDIDATE"), null).statusCode());
    }

    @Test
    void rejectsAnUnknownHiringManager() throws Exception {
        HttpResponse<String> response = send("POST", "/api/v1/jobs", token(RECRUITER, "RECRUITER"),
                "{\"title\":\"QA\",\"hiringManagerId\":404}");
        assertEquals(400, response.statusCode(), response.body());
    }

    private static void expect(HttpResponse<String> response, String status) {
        assertEquals(200, response.statusCode(), response.body());
        assertTrue(response.body().contains("\"status\":\"" + status + "\""), response.body());
    }

    private HttpResponse<String> send(String method, String path, String token, String json) throws Exception {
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

    private String token(long userId, String role) {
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
