package com.ats.support;

import com.ats.shared.security.access.AccessGrantsCache;
import com.ats.shared.security.jwt.JwtVerifier;
import com.sun.net.httpserver.HttpServer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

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
    private static final AtomicInteger SEQUENCE = new AtomicInteger();
    private static final Map<Long, String> ROLES = new ConcurrentHashMap<>();
    /** Correlation id and access token of the calls to identity-service. */
    protected static final Map<String, String> IDENTITY_CALLS = new ConcurrentHashMap<>();
    private static final HttpServer IDENTITY = startIdentityStub();

    /** Without Redis: the grants are read from the stub on every request. */
    @MockitoBean
    private AccessGrantsCache grantsCache;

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

    /** Also gives the user this role in the stub of identity-service. */
    protected String token(long userId, String role) {
        ROLES.put(userId, role);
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
                IDENTITY_CALLS.put(exchange.getRequestHeaders().getFirst("X-Correlation-Id"),
                        String.valueOf(exchange.getRequestHeaders().getFirst("Authorization")));
                String body = null;
                if (path.equals("/internal/departments/names")) {
                    body = "{\"1\":\"Engineering\"}";
                } else if (path.equals("/internal/users/" + MANAGER)) {
                    body = "{\"id\":12,\"fullName\":\"Test Manager\",\"email\":\"manager@example.com\","
                            + "\"role\":\"HIRING_MANAGER\","
                            + "\"status\":\"ACTIVE\",\"emailVerified\":true}";
                } else if (path.endsWith("/grants")) {
                    body = grants(ROLES.get(Long.valueOf(path.split("/")[3])));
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

    /** The permissions the role has after the migration of identity-service. */
    private static String grants(String role) throws IOException {
        if (role == null) {
            return null;
        }
        String migration = Files.readString(Path.of(
                "../identity-service/src/main/resources/db/migration/V017__create_permission_tables.sql"));
        String permissions = Pattern.compile("\\('" + role + "', '(\\w+)'\\)").matcher(migration).results()
                .map(match -> "\"" + match.group(1) + "\"").collect(Collectors.joining(","));
        return "{\"roles\":[\"" + role + "\"],\"permissions\":[" + permissions + "]}";
    }

    protected String recruiter() {
        return token(RECRUITER, "RECRUITER");
    }

    protected String manager() {
        return token(MANAGER, "HIRING_MANAGER");
    }

    /** An address no other test uses. */
    protected static String email() {
        return "candidate" + SEQUENCE.incrementAndGet() + "@example.com";
    }

    /** Path of a new job published by {@link #RECRUITER}. */
    protected String publishedJob(int openings) throws Exception {
        return publishedJob(openings, recruiter());
    }

    protected String publishedJob(int openings, String recruiter) throws Exception {
        HttpResponse<String> created = send("POST", "/api/v1/jobs", recruiter, form(openings, null));
        assertEquals(201, created.statusCode(), created.body());
        String job = "/api/v1/jobs/" + number(created, "id");
        expect(send("POST", job + "/publish", recruiter, null), "PUBLISHED");
        return job;
    }

    protected static String form(int openings, Integer version) {
        return """
                {"title":"Test Job","departmentId":1,"employmentType":"FULL_TIME","positionsCount":%d,
                 "description":"<p>Build the ATS</p>","skillIds":[1],"hiringManagerId":%d,
                 "requiresApproval":false,"salaryMin":20000000,"salaryMax":50000000,"version":%s}
                """.formatted(openings, MANAGER, version);
    }

    /** Applies on the Career Site; returns the path of the application. */
    protected String apply(String job, String email) throws Exception {
        return apply(job, email, Map.of());
    }

    protected String apply(String job, String email, Map<String, String> otherFields) throws Exception {
        HttpResponse<String> response = submit(job, email, otherFields);
        assertEquals(201, response.statusCode(), response.body());
        return "/api/v1/applications/" + number(response, "applicationId");
    }

    protected HttpResponse<String> submit(String job, String email, Map<String, String> otherFields)
            throws Exception {
        Map<String, String> fields = new LinkedHashMap<>(
                Map.of("fullName", "Test Candidate", "email", email, "privacyConsent", "true"));
        fields.putAll(otherFields);
        return upload(job.replace("/api/v1/jobs", "/api/v1/public/jobs") + "/applications", null, fields, "cv",
                List.of("sample-cv.pdf"));
    }

    /** Kanban moves by the recruiter, in order. */
    protected void move(String application, String... stages) throws Exception {
        for (String stage : stages) {
            expect(send("POST", application + "/move", recruiter(), "{\"toStatus\":\"" + stage + "\"}"), stage);
        }
    }

    /** From New to HM Interview: both interviews are scheduled and the technical one is passed. */
    protected void toHmInterview(String application) throws Exception {
        move(application, "CV_SCREENING", "CV_PASSED");
        int interview = number(scheduled(technical(application, freeInterviewer(), freeSlot())), "id");
        expect(importResult(interview, "Pass"), "COMPLETED");
        scheduled(hmInterview(application, freeSlot()));
    }

    protected static HttpResponse<String> scheduled(HttpResponse<String> response) {
        assertEquals(201, response.statusCode(), response.body());
        return response;
    }

    /** One hour with this interviewer. */
    protected HttpResponse<String> technical(String application, String interviewerEmail, Instant start)
            throws Exception {
        uploadTemplate();
        return send("POST", "/api/v1/interviews", recruiter(), """
                {"round":"TECHNICAL","candidates":[{"applicationId":%s,"scheduledAt":"%s"}],"durationMinutes":60,
                 "interviewerName":"Panel","interviewerEmail":"%s"}
                """.formatted(id(application), start, interviewerEmail));
    }

    protected HttpResponse<String> hmInterview(String application, Instant start) throws Exception {
        return send("POST", "/api/v1/interviews", recruiter(), """
                {"round":"HIRING_MANAGER","candidates":[{"applicationId":%s,"scheduledAt":"%s"}]}
                """.formatted(id(application), start));
    }

    /** Imports completed Interview Notes; {@code result} is Pass or Fail. */
    protected HttpResponse<String> importResult(int interview, String result) throws Exception {
        Map<String, Object> notes = new LinkedHashMap<>();
        notes.put("Interviewer Name:", "Panel");
        notes.put("Interview Date:", LocalDate.now());
        notes.put("Result (Pass/Fail):", result);
        notes.put("Evaluation Score (1-10):", 7);
        notes.put("Comments:", "Good SQL");
        return uploadFiles("/api/v1/interviews/" + interview + "/notes", recruiter(), Map.of(), "file",
                Map.of("notes.xlsx", Workbooks.keyValue(notes)));
    }

    protected void uploadTemplate() throws Exception {
        HttpResponse<String> active = send("GET", "/api/v1/interview-templates?active=true", recruiter(), null);
        if (!active.body().contains("\"id\":")) {
            scheduled(uploadFiles("/api/v1/interview-templates", token(1, "ADMIN"), Map.of(), "file",
                    Map.of("template.xlsx", Workbooks.emptyTemplate())));
        }
    }

    /** A time no other test uses. */
    protected static Instant freeSlot() {
        return Instant.now().truncatedTo(ChronoUnit.HOURS).plus(24 + 2L * SEQUENCE.incrementAndGet(),
                ChronoUnit.HOURS);
    }

    protected static String freeInterviewer() {
        return "panel" + SEQUENCE.incrementAndGet() + "@example.com";
    }

    protected static String id(String path) {
        return path.substring(path.lastIndexOf('/') + 1);
    }

    /** Applies and goes through the whole pipeline up to OFFERED. */
    protected String offered(String job, String email) throws Exception {
        String application = apply(job, email);
        toHmInterview(application);
        expect(send("POST", application + "/hm-decision", manager(), "{\"decision\":\"APPROVE\",\"teamId\":1}"),
                "OFFERED");
        return application;
    }

    /** An offer that only the hiring manager has to approve, approved and ready to send; returns its path. */
    protected String approvedOffer(String application) throws Exception {
        String offer = draftOffer(application, 40_000_000);
        expect(send("POST", offer + "/submit", recruiter(), null), "PENDING_APPROVAL");
        expect(send("POST", offer + "/decision", manager(), "{\"decision\":\"APPROVE\"}"), "APPROVED");
        return offer;
    }

    protected String sentOffer(String application) throws Exception {
        String offer = approvedOffer(application);
        expect(send("POST", offer + "/send", recruiter(), null), "SENT");
        return offer;
    }

    protected String draftOffer(String application, long salary) throws Exception {
        HttpResponse<String> created = send("POST", application + "/offers", recruiter(), terms(salary));
        assertEquals(201, created.statusCode(), created.body());
        return "/api/v1/offers/" + number(created, "id");
    }

    protected static String terms(long salary) {
        return """
                {"baseSalary":%d,"currency":"VND","startDate":"%s","validityDays":5,
                 "candidateNotes":"Welcome","internalNotes":"Strong candidate"}
                """.formatted(salary, LocalDate.now().plusDays(30));
    }

    /** As notification-service: no user token but the internal one. */
    protected HttpResponse<String> internal(String path) throws Exception {
        return internal("POST", path);
    }

    protected HttpResponse<String> internal(String method, String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("X-Internal-Token", INTERNAL_TOKEN).method(method, HttpRequest.BodyPublishers.noBody()).build();
        try (HttpClient client = HttpClient.newHttpClient()) {
            return client.send(request, HttpResponse.BodyHandlers.ofString());
        }
    }

    protected byte[] download(String path, String token) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Authorization", "Bearer " + token).build();
        try (HttpClient client = HttpClient.newHttpClient()) {
            HttpResponse<byte[]> response = client.send(request, HttpResponse.BodyHandlers.ofByteArray());
            assertEquals(200, response.statusCode());
            return response.body();
        }
    }

    protected static String text(HttpResponse<String> response, String field) {
        Matcher matcher = Pattern.compile("\"" + field + "\":\"([^\"]*)\"").matcher(response.body());
        assertTrue(matcher.find(), response.body());
        return matcher.group(1);
    }

    /** Sends the requests at the same moment; returns the status codes in ascending order. */
    protected static List<Integer> together(List<Callable<HttpResponse<String>>> requests) throws Exception {
        try (ExecutorService threads = Executors.newFixedThreadPool(requests.size())) {
            List<Integer> codes = new ArrayList<>();
            for (Future<HttpResponse<String>> answer : threads.invokeAll(requests)) {
                codes.add(answer.get().statusCode());
            }
            return codes.stream().sorted().toList();
        }
    }

    /** multipart/form-data; the files are test resources of {@code /cv}, or any text when there is none. */
    protected HttpResponse<String> upload(String path, String token, Map<String, String> fields, String filePart,
                                          List<String> files) throws Exception {
        Map<String, byte[]> contents = new LinkedHashMap<>();
        for (String file : files) {
            try (InputStream content = CoreApiTest.class.getResourceAsStream("/cv/" + file)) {
                contents.put(file, content == null ? "plain text".getBytes(StandardCharsets.UTF_8)
                        : content.readAllBytes());
            }
        }
        return uploadFiles(path, token, fields, filePart, contents);
    }

    private HttpResponse<String> uploadFiles(String path, String token, Map<String, String> fields, String filePart,
                                             Map<String, byte[]> files) throws Exception {
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        for (Map.Entry<String, String> field : fields.entrySet()) {
            body.writeBytes(("--ats-test\r\nContent-Disposition: form-data; name=\"" + field.getKey() + "\"\r\n\r\n"
                    + field.getValue() + "\r\n").getBytes(StandardCharsets.UTF_8));
        }
        for (Map.Entry<String, byte[]> file : files.entrySet()) {
            body.writeBytes(("--ats-test\r\nContent-Disposition: form-data; name=\"" + filePart + "\"; filename=\""
                    + file.getKey() + "\"\r\nContent-Type: application/octet-stream\r\n\r\n").getBytes(StandardCharsets.UTF_8));
            body.writeBytes(file.getValue());
            body.writeBytes("\r\n".getBytes(StandardCharsets.UTF_8));
        }
        body.writeBytes("--ats-test--\r\n".getBytes(StandardCharsets.UTF_8));
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "multipart/form-data; boundary=ats-test")
                .POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray()));
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        try (HttpClient client = HttpClient.newHttpClient()) {
            return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
        }
    }

    /** The first number with this name in the JSON. */
    protected static int number(HttpResponse<String> response, String field) {
        Matcher matcher = Pattern.compile("\"" + field + "\":(\\d+)").matcher(response.body());
        assertTrue(matcher.find(), response.body());
        return Integer.parseInt(matcher.group(1));
    }
}
