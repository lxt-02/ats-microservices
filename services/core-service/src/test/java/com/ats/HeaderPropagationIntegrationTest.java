package com.ats;

import com.ats.support.CoreApiTest;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The Feign clients tell the other service who is asking and in which request. */
class HeaderPropagationIntegrationTest extends CoreApiTest {

    @Test
    void theNextServiceGetsTheTokenAndTheCorrelationIdOfTheRequest() throws Exception {
        String correlationId = UUID.randomUUID().toString();
        String token = recruiter();

        HttpResponse<String> response = call("GET", "/api/v1/jobs", correlationId, token, null);

        assertEquals(200, response.statusCode(), response.body());
        assertEquals(correlationId, response.headers().firstValue("X-Correlation-Id").orElseThrow());
        assertEquals("Bearer " + token, IDENTITY_CALLS.get(correlationId));
    }

    @Test
    void theAuditLogNamesTheUserBehindACallOfAnotherService() throws Exception {
        String application = apply(publishedJob(1), email());
        String move = "{\"toStatus\":\"CV_SCREENING\",\"actor\":\"notification-service\"}";
        String path = "/internal/applications/" + id(application) + "/moves";

        assertEquals(401, call("POST", path, "no-internal-token", recruiter(), move).statusCode());
        assertEquals(200, call("POST", path, "with-internal-token", recruiter(), move, "X-Internal-Token",
                "test-internal-token").statusCode());

        String log = send("GET", "/api/v1/audit-logs?entityType=APPLICATION&action=UPDATE&entityId=" + id(application),
                token(1, "ADMIN"), null).body();
        assertEquals(List.of((int) RECRUITER), JsonPath.read(log, "$.data.items[*].userId"));
    }

    private HttpResponse<String> call(String method, String path, String correlationId, String token, String body,
                                      String... headers) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .method(method, body == null ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(body))
                .headers("Content-Type", "application/json", "X-Correlation-Id", correlationId,
                        "Authorization", "Bearer " + token);
        if (headers.length > 0) {
            request.headers(headers);
        }
        try (HttpClient client = HttpClient.newHttpClient()) {
            return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
        }
    }
}
