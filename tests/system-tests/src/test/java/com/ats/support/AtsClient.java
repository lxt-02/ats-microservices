package com.ats.support;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The system as a browser and a mailbox see it: the API through the gateway and the emails in Mailpit. Addresses and
 * the JWT secret are those of docker-compose.yml unless ATS_URL, ATS_MAILPIT_URL and ATS_JWT_SECRET say otherwise.
 */
public final class AtsClient {

    private static final String API = setting("ATS_URL", "http://localhost:8080");
    private static final String MAILPIT = setting("ATS_MAILPIT_URL", "http://localhost:8025");
    private static final String JWT_SECRET = setting("ATS_JWT_SECRET",
            "dev-only-change-this-ats-jwt-secret-32-chars-minimum");
    /** An active admin account; the one of ATS_FIRST_ADMIN_EMAIL has id 1 when the database was empty. */
    public static final long ADMIN_ID = Long.parseLong(setting("ATS_ADMIN_ID", "1"));
    private static final Duration PATIENCE = Duration.ofSeconds(30);
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final HttpClient HTTP = HttpClient.newHttpClient();

    private AtsClient() {
    }

    private static String setting(String name, String fallback) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? fallback : value;
    }

    /** Staff sign in with SSO, which a test cannot do; it signs a token with the development secret instead. */
    public static String token(long userId, String role) throws Exception {
        String input = encode("{\"alg\":\"HS256\",\"typ\":\"JWT\"}") + "." + encode(("{\"iss\":\"ats-auth-service\","
                + "\"sub\":\"%d\",\"roles\":[\"%s\"],\"typ\":\"access\",\"exp\":%d}").formatted(userId, role,
                Instant.now().plusSeconds(600).getEpochSecond()));
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(JWT_SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return input + "." + Base64.getUrlEncoder().withoutPadding()
                .encodeToString(mac.doFinal(input.getBytes(StandardCharsets.UTF_8)));
    }

    private static String encode(String value) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }

    /** Calls the API and returns {@code data} of a successful answer. */
    public static JsonNode call(String method, String path, String token, String body) throws Exception {
        return data(path, send(method, path, token, body));
    }

    private static JsonNode data(String path, HttpResponse<String> response) {
        assertTrue(response.statusCode() < 300, path + ": " + response.statusCode() + " " + response.body());
        return JSON.readTree(response.body()).path("data");
    }

    public static HttpResponse<String> send(String method, String path, String token, String body) throws Exception {
        return send(HttpRequest.newBuilder(URI.create(API + path))
                .method(method, body == null ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(body))
                .header("Content-Type", "application/json"), token);
    }

    private static HttpResponse<String> send(HttpRequest.Builder request, String token) throws Exception {
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        return HTTP.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    /** Opens the API behind a link of an email. Waits when the limit of 10 per minute is reached (NFR-SEC-09). */
    public static JsonNode open(String method, String path, String body) throws Exception {
        for (int attempt = 0; attempt < 12; attempt++) {
            HttpResponse<String> response = send(method, path, null, body);
            if (response.statusCode() != 429) {
                assertEquals(200, response.statusCode(), response.body());
                return JSON.readTree(response.body()).path("data");
            }
            Thread.sleep(6000);
        }
        throw new AssertionError("Still too many attempts: " + path);
    }

    public static JsonNode upload(String path, String token, Map<String, String> fields, String part, String fileName,
                                  byte[] file) throws Exception {
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        for (Map.Entry<String, String> field : fields.entrySet()) {
            body.writeBytes(("--ats-test\r\nContent-Disposition: form-data; name=\"" + field.getKey() + "\"\r\n\r\n"
                    + field.getValue() + "\r\n").getBytes(StandardCharsets.UTF_8));
        }
        body.writeBytes(("--ats-test\r\nContent-Disposition: form-data; name=\"" + part + "\"; filename=\"" + fileName
                + "\"\r\nContent-Type: application/octet-stream\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        body.writeBytes(file);
        body.writeBytes("\r\n--ats-test--\r\n".getBytes(StandardCharsets.UTF_8));
        return data(path, send(HttpRequest.newBuilder(URI.create(API + path))
                .header("Content-Type", "multipart/form-data; boundary=ats-test")
                .POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray())), token));
    }

    /** The email with these words in its subject, as soon as it arrives. */
    public static JsonNode email(String to, String subject) throws Exception {
        String query = URLEncoder.encode("to:\"" + to + "\" subject:\"" + subject + "\"", StandardCharsets.UTF_8);
        return eventually("email \"" + subject + "\" to " + to, () -> {
            JsonNode found = mailpit("/api/v1/search?query=" + query).path("messages");
            return found.isEmpty() ? Optional.empty()
                    : Optional.of(mailpit("/api/v1/message/" + found.get(0).path("ID").asString()));
        });
    }

    /** The token at the end of a link such as {@code /offers/{token}}. */
    public static String linkToken(JsonNode email, String page) {
        Matcher matcher = Pattern.compile(Pattern.quote(page) + "([A-Za-z0-9_-]{20,})")
                .matcher(email.path("HTML").asString());
        assertTrue(matcher.find(), "no link to " + page + " in " + email.path("Subject"));
        return matcher.group(1);
    }

    private static JsonNode mailpit(String path) throws Exception {
        return JSON.readTree(HTTP.send(HttpRequest.newBuilder(URI.create(MAILPIT + path)).build(),
                HttpResponse.BodyHandlers.ofString()).body());
    }

    /** Events and emails take a moment. */
    public static <T> T eventually(String what, Callable<Optional<T>> attempt) throws Exception {
        Instant end = Instant.now().plus(PATIENCE);
        while (Instant.now().isBefore(end)) {
            Optional<T> result = attempt.call();
            if (result.isPresent()) {
                return result.get();
            }
            Thread.sleep(250);
        }
        throw new AssertionError("Not within " + PATIENCE.toSeconds() + " seconds: " + what);
    }
}
