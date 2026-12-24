package com.ats;

import com.ats.support.CoreApiTest;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** BRULE-18 and lost updates, over real HTTP: from the Career Site application to the accepted offer. */
class JobOpeningsIntegrationTest extends CoreApiTest {

    private static final AtomicInteger SEQUENCE = new AtomicInteger();

    @Test
    void theLastHireClosesTheJobAndNoOneElseCanBeHired() throws Exception {
        String job = publishedJob(1);
        String first = offered(job);
        String second = offered(job);

        assertEquals(200, accept(first).statusCode());
        HttpResponse<String> filled = get(job);
        expect(filled, "CLOSED");
        assertEquals(1, number(filled, "hiredCount"));

        HttpResponse<String> refused = accept(second);
        assertEquals(409, refused.statusCode(), refused.body());
        assertTrue(refused.body().contains("JOB_R9"), refused.body());
        // Rolled back: the second candidate is still waiting, the recruiter decides
        expect(send("GET", second, recruiter(), null), "OFFERED");

        // Kanban drag & drop follows the same rule
        assertEquals(409, send("POST", second + "/move", recruiter(), "{\"toStatus\":\"HIRED\"}").statusCode());

        // One more opening: reopen, raise the number, publish, hire
        expect(send("POST", job + "/reopen", recruiter(), null), "DRAFT");
        assertEquals(409, send("POST", job + "/publish", recruiter(), null).statusCode());
        assertEquals(200, send("PUT", job, recruiter(), form(2, null)).statusCode());
        expect(send("POST", job + "/publish", recruiter(), null), "PUBLISHED");
        assertEquals(200, accept(second).statusCode());
        expect(get(job), "CLOSED");
    }

    @Test
    void openingsCannotBeReducedBelowTheHires() throws Exception {
        String job = publishedJob(3);
        assertEquals(200, accept(offered(job)).statusCode());
        assertEquals(200, accept(offered(job)).statusCode());
        expect(get(job), "PUBLISHED");

        HttpResponse<String> refused = send("PUT", job, recruiter(), form(1, null));
        assertEquals(409, refused.statusCode(), refused.body());
        assertTrue(refused.body().contains("JOB_R10"), refused.body());
        expect(send("PUT", job, recruiter(), form(2, null)), "CLOSED");
    }

    @Test
    void twoHiresForTheLastOpeningAtTheSameMoment() throws Exception {
        for (int round = 0; round < 5; round++) {
            String job = publishedJob(1);
            assertEquals(List.of(200, 409), together(offered(job), offered(job)));
            assertEquals(1, number(get(job), "hiredCount"));
        }
    }

    @Test
    void twoHiresAtTheSameMomentBothSucceedWhenThereIsRoom() throws Exception {
        for (int round = 0; round < 5; round++) {
            String job = publishedJob(2);
            assertEquals(List.of(200, 200), together(offered(job), offered(job)));
            assertEquals(2, number(get(job), "hiredCount"));
            expect(get(job), "CLOSED");
        }
    }

    @Test
    void acceptingTheSameOfferTwiceCountsOnce() throws Exception {
        for (int round = 0; round < 5; round++) {
            String job = publishedJob(3);
            String application = offered(job);
            assertEquals(List.of(200, 409), together(application, application));
            assertEquals(1, number(get(job), "hiredCount"));
        }
    }

    @Test
    void anEditBasedOnAnOldCopyIsRefused() throws Exception {
        String job = publishedJob(2);
        int version = number(get(job), "version");

        HttpResponse<String> first = send("PUT", job, recruiter(), form(3, version));
        assertEquals(200, first.statusCode(), first.body());
        assertEquals(version + 1, number(first, "version"));

        HttpResponse<String> second = send("PUT", job, recruiter(), form(4, version));
        assertEquals(409, second.statusCode(), second.body());
        assertEquals(3, number(get(job), "positionsCount"));
    }

    private List<Integer> together(String... applications) {
        List<CompletableFuture<Integer>> answers = java.util.Arrays.stream(applications)
                .map(application -> CompletableFuture.supplyAsync(() -> {
                    try {
                        return accept(application).statusCode();
                    } catch (Exception ex) {
                        throw new IllegalStateException(ex);
                    }
                })).toList();
        return answers.stream().map(CompletableFuture::join).sorted().toList();
    }

    private HttpResponse<String> accept(String application) throws Exception {
        return send("POST", application + "/offer-outcome", recruiter(), "{\"accepted\":true}");
    }

    private HttpResponse<String> get(String job) throws Exception {
        return send("GET", job, recruiter(), null);
    }

    private String recruiter() {
        return token(RECRUITER, "RECRUITER");
    }

    private String publishedJob(int openings) throws Exception {
        HttpResponse<String> created = send("POST", "/api/v1/jobs", recruiter(), form(openings, null));
        assertEquals(201, created.statusCode(), created.body());
        String job = "/api/v1/jobs/" + number(created, "id");
        expect(send("POST", job + "/publish", recruiter(), null), "PUBLISHED");
        return job;
    }

    private static String form(int openings, Integer version) {
        return """
                {"title":"Openings Test","departmentId":1,"employmentType":"FULL_TIME","positionsCount":%d,
                 "description":"<p>Build the ATS</p>","skillIds":[1],"hiringManagerId":%d,
                 "requiresApproval":false,"version":%s}
                """.formatted(openings, MANAGER, version);
    }

    /** Applies on the Career Site and goes through the whole pipeline up to OFFERED. */
    private String offered(String job) throws Exception {
        String application = "/api/v1/applications/" + number(apply(job), "applicationId");
        for (String stage : List.of("CV_SCREENING", "CV_PASSED", "TECHNICAL_INTERVIEW", "TECH_PASSED",
                "HM_INTERVIEW")) {
            expect(send("POST", application + "/move", recruiter(), "{\"toStatus\":\"" + stage + "\"}"), stage);
        }
        expect(send("POST", application + "/hm-decision", token(MANAGER, "HIRING_MANAGER"),
                "{\"decision\":\"APPROVE\",\"teamId\":1}"), "OFFERED");
        return application;
    }

    private HttpResponse<String> apply(String job) throws Exception {
        String boundary = "ats-test";
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        String fields = "--ats-test\r\nContent-Disposition: form-data; name=\"fullName\"\r\n\r\nTest Candidate\r\n"
                + "--ats-test\r\nContent-Disposition: form-data; name=\"email\"\r\n\r\nopenings"
                + SEQUENCE.incrementAndGet() + "@example.com\r\n"
                + "--ats-test\r\nContent-Disposition: form-data; name=\"cv\"; filename=\"cv.pdf\"\r\n"
                + "Content-Type: application/pdf\r\n\r\n";
        body.write(fields.getBytes(StandardCharsets.UTF_8));
        try (var cv = getClass().getResourceAsStream("/cv/sample-cv.pdf")) {
            cv.transferTo(body);
        }
        body.write("\r\n--ats-test--\r\n".getBytes(StandardCharsets.UTF_8));
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port
                        + job.replace("/api/v1/jobs", "/api/v1/public/jobs") + "/applications"))
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray())).build();
        try (HttpClient client = HttpClient.newHttpClient()) {
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            assertEquals(201, response.statusCode(), response.body());
            return response;
        }
    }

    private static int number(HttpResponse<String> response, String field) {
        Matcher matcher = Pattern.compile("\"" + field + "\":(\\d+)").matcher(response.body());
        assertTrue(matcher.find(), response.body());
        return Integer.parseInt(matcher.group(1));
    }
}
