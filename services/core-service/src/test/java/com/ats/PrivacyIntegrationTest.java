package com.ats;

import com.ats.candidate.application.event.ApplicationStatusChangedEvent;
import com.ats.privacy.application.event.CandidateErasureConfirmedEvent;
import com.ats.privacy.application.event.CandidateErasureRequestedEvent;
import com.ats.privacy.application.event.PrivacyLinkRequestedEvent;
import com.ats.privacy.application.event.PrivacyRequestDelayedEvent;
import com.ats.privacy.application.event.PrivacyRequestFinishedEvent;
import com.ats.privacy.application.usecase.ApplyRetentionUseCase;
import com.ats.privacy.application.usecase.FollowUpErasuresUseCase;
import com.ats.shared.messaging.EventConsumer;
import com.ats.shared.messaging.EventMessage;
import com.ats.support.CoreApiTest;
import com.ats.support.RecordedEvents;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.ObjectMapper;

import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** UC-01.14, UC-04.9 and the retention run (function 28) over real HTTP. */
class PrivacyIntegrationTest extends CoreApiTest {

    private static final String LINKS = "/api/v1/public/personal-data/links";
    private static final String REQUESTS = "/api/v1/privacy/requests";

    @Autowired
    private ApplyRetentionUseCase retention;
    @Autowired
    private FollowUpErasuresUseCase followUp;
    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private EventConsumer consumer;

    @Autowired
    private ObjectMapper json;
    @Autowired
    private RecordedEvents events;
    @Value("${ats.storage.cv-directory}")
    private String cvDirectory;

    @BeforeEach
    void clearEvents() {
        events.clear();
    }

    @Test
    void nobodyLearnsWhetherAnAddressIsKnown() throws Exception {
        String email = email();
        apply(publishedJob(1), email);
        HttpResponse<String> known = requestLink(email.toUpperCase());
        assertEquals(1, events.stream(PrivacyLinkRequestedEvent.class).count());
        HttpResponse<String> unknown = requestLink(email());
        assertEquals(200, known.statusCode());
        assertEquals(text(known, "message"), text(unknown, "message"));
        // Neither the unknown address nor asking again at once sends an email
        requestLink(email);
        assertEquals(1, events.stream(PrivacyLinkRequestedEvent.class).count());
        assertEquals(400, requestLink("no-address").statusCode());
    }

    @Test
    void aLinkIsGoodForOneChoice() throws Exception {
        String email = email();
        String application = apply(publishedJob(1), email, Map.of("talentPoolConsent", "true",
                "coverLetter", "I would like to join"));
        send("POST", application + "/notes", recruiter(), "{\"content\":\"Secret opinion\"}");
        String page = page(email);
        assertTrue(send("GET", page, null, null).body().contains("\"inTalentPool\":true"));

        Map<String, byte[]> files = unzip(page + "/export");
        String json = new String(files.get("personal-data.json"), StandardCharsets.UTF_8);
        assertTrue(json.contains(email) && json.contains("I would like to join") && json.contains("Test Job"), json);
        assertFalse(json.contains("Secret opinion"), json);
        assertEquals(1, files.keySet().stream().filter(name -> name.matches("files/cv-\\d+-sample-cv.pdf")).count());

        assertEquals(409, send("GET", page, null, null).statusCode());
        HttpResponse<String> used = send("POST", page + "/erase", null, null);
        assertEquals(409, used.statusCode());
        assertTrue(used.body().contains("PRIVACY_R3"), used.body());

        String next = page(email);
        assertEquals(200, send("POST", next + "/withdraw-talent-pool", null, null).statusCode());
        assertTrue(send("GET", page(email), null, null).body().contains("\"inTalentPool\":false"));
    }

    @Test
    void anExpiredLinkIsRefused() throws Exception {
        String email = email();
        apply(publishedJob(1), email);
        String page = page(email);
        jdbc.update("UPDATE privacy_links SET expires_at = ? WHERE email = ?",
                Timestamp.from(Instant.now().minusSeconds(1)), email);
        assertEquals(409, send("GET", page, null, null).statusCode());
        followUp.execute();
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM privacy_links WHERE email = ?", Integer.class,
                email));
    }

    @Test
    void erasingRemovesThePersonAndKeepsTheHistory() throws Exception {
        String email = email();
        String job = publishedJob(1);
        String application = offered(job, email);
        send("POST", application + "/notes", recruiter(), "{\"content\":\"Good\"}");
        String offer = sentOffer(application);
        assertEquals(1, number(send("GET", "/api/v1/candidates?keyword=" + email, recruiter(), null), "totalElements"));
        long candidate = candidateOf(application);
        List<String> keys = jdbc.queryForList("SELECT file_path FROM cvs WHERE candidate_id = ?", String.class,
                candidate);
        assertEquals(1, storedFiles(keys));

        String page = page(email);
        expect(send("POST", page + "/erase", null, null), "IN_PROGRESS");

        // The open offer gave its opening back, and the application is closed without a rejection letter
        assertEquals("WITHDRAWN", jdbc.queryForObject("SELECT status FROM offers WHERE id = ?", String.class,
                Long.valueOf(id(offer))));
        assertEquals("REJECTED", jdbc.queryForObject("SELECT status FROM applications WHERE id = ?", String.class,
                Long.valueOf(id(application))));
        assertEquals(0, jdbc.queryForObject("SELECT reserved_count FROM jobs WHERE id = ?", Integer.class,
                Long.valueOf(id(job))));
        assertFalse(events.stream(ApplicationStatusChangedEvent.class)
                .filter(event -> "REJECTED".equals(event.toStatus())).findFirst().orElseThrow().candidateInformed());

        Map<String, Object> row = jdbc.queryForMap("SELECT full_name, email, phone FROM candidates WHERE id = ?",
                candidate);
        row.values().forEach(value -> assertNull(value));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM cvs WHERE candidate_id = ? AND (parsed_data IS NOT "
                + "NULL OR content_text IS NOT NULL OR file_path <> '')", Integer.class, candidate));
        assertEquals(0, storedFiles(keys));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM interviews WHERE candidate_id = ? AND (comments IS "
                + "NOT NULL OR notes_file_key IS NOT NULL)", Integer.class, candidate));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM offers WHERE application_id = ? AND (internal_notes "
                + "IS NOT NULL OR candidate_notes IS NOT NULL)", Integer.class, Long.valueOf(id(application))));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM evaluation_notes WHERE application_id = ?",
                Integer.class, Long.valueOf(id(application))));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM match_scores WHERE candidate_id = ?", Integer.class,
                candidate));
        assertTrue(jdbc.queryForObject("SELECT COUNT(*) FROM stage_transitions WHERE application_id = ?",
                Integer.class, Long.valueOf(id(application))) > 5);

        assertEquals(404, send("GET", application, recruiter(), null).statusCode());
        assertEquals(404, send("GET", "/api/v1/candidates/" + candidate, recruiter(), null).statusCode());
        assertEquals(0, number(send("GET", "/api/v1/candidates?keyword=" + email, recruiter(), null), "totalElements"));
        assertEquals(200, send("GET", offer, recruiter(), null).statusCode());

        // The other services confirm; only then the request is complete and the last email goes out
        long request = requestOf(candidate);
        assertEquals(204, internal("GET", "/internal/privacy-requests/" + request + "/last-email").statusCode());
        assertEquals(email, text(internal("GET", "/internal/privacy-requests/" + request), "email"));
        confirm(request, "NOTIFICATION");
        assertEquals("IN_PROGRESS", status(request));
        confirm(request, "IDENTITY");
        confirm(request, "IDENTITY");
        assertEquals("COMPLETED", status(request));
        assertEquals(1, events.stream(PrivacyRequestFinishedEvent.class).count());
        assertEquals(email, text(internal("GET", "/internal/privacy-requests/" + request + "/last-email"),
                "recipientEmail"));
        assertEquals(204, internal("/internal/privacy-requests/" + request + "/last-email/sent").statusCode());
        assertNull(jdbc.queryForObject("SELECT email FROM privacy_requests WHERE id = ?", String.class, request));

        // Applying again makes a new candidate
        String again = apply(publishedJob(1), email);
        assertFalse(candidate == candidateOf(again));
    }

    @Test
    void servicesThatWereDownAreAskedAgain() throws Exception {
        String email = email();
        String application = apply(publishedJob(1), email);
        expect(send("POST", page(email) + "/erase", null, null), "IN_PROGRESS");
        long request = requestOf(candidateOf(application));
        confirm(request, "IDENTITY");
        jdbc.update("UPDATE privacy_requests SET created_at = ? WHERE id = ?",
                Timestamp.from(Instant.now().minus(Duration.ofHours(25))), request);
        followUp.execute();
        followUp.execute();
        assertEquals(List.of(List.of("NOTIFICATION")), events.stream(PrivacyRequestDelayedEvent.class)
                .filter(event -> event.requestId() == request).map(PrivacyRequestDelayedEvent::pendingServices)
                .toList());
        assertEquals(3, events.stream(CandidateErasureRequestedEvent.class)
                .filter(event -> event.requestId() == request).count());

        String admin = token(1, "ADMIN");
        HttpResponse<String> list = send("GET", REQUESTS, admin, null);
        assertTrue(list.body().contains("\"NOTIFICATION\":\"PENDING\""), list.body());
        assertEquals(200, send("POST", REQUESTS + "/" + request + "/retry", admin, null).statusCode());
        assertEquals(403, send("GET", REQUESTS, recruiter(), null).statusCode());
        confirm(request, "NOTIFICATION");
        assertEquals(409, send("POST", REQUESTS + "/" + request + "/retry", admin, null).statusCode());
    }

    @Test
    void anAdminDecidesForSomebodyWhoWasHired() throws Exception {
        String admin = token(1, "ADMIN");
        long refused = hiredRequest();
        assertEquals("WAITING_FOR_ADMIN", status(refused));
        assertEquals(400, send("POST", REQUESTS + "/" + refused + "/refuse", admin, "{}").statusCode());
        expect(send("POST", REQUESTS + "/" + refused + "/refuse", admin, "{\"reason\":\"Kept by law\"}"), "REFUSED");
        assertEquals("Kept by law", text(internal("GET", "/internal/privacy-requests/" + refused + "/last-email"),
                "message"));
        assertEquals(409, send("POST", REQUESTS + "/" + refused + "/close", admin, null).statusCode());

        long closed = hiredRequest();
        expect(send("POST", REQUESTS + "/" + closed + "/close", admin, null), "CLOSED");
        assertEquals(204, internal("GET", "/internal/privacy-requests/" + closed + "/last-email").statusCode());
    }

    @Test
    void retentionDependsOnTheConsent() throws Exception {
        String job = publishedJob(9);
        String without = rejected(job, Map.of());
        String recent = rejected(job, Map.of());
        String pool = rejected(job, Map.of("talentPoolConsent", "true"));
        String expired = rejected(job, Map.of("talentPoolConsent", "true"));
        String withdrawn = rejected(job, Map.of("talentPoolConsent", "true"));
        String open = apply(job, email());
        closedDaysAgo(without, 31);
        closedDaysAgo(recent, 29);
        closedDaysAgo(pool, 300);
        closedDaysAgo(expired, 400);
        closedDaysAgo(withdrawn, 300);
        closedDaysAgo(open, 400);
        jdbc.update("UPDATE candidate_consents SET withdrawn_at = ? WHERE candidate_id = ? AND purpose = 'TALENT_POOL'",
                Timestamp.from(Instant.now().minus(Duration.ofDays(31))), candidateOf(withdrawn));

        // Never before the full period since the module was installed
        Timestamp installed = jdbc.queryForObject("SELECT retention_since FROM privacy_settings", Timestamp.class);
        retention.execute();
        assertFalse(erased(without));
        jdbc.update("UPDATE privacy_settings SET retention_since = ?",
                Timestamp.from(Instant.now().minus(Duration.ofDays(1000))));
        try {
            retention.execute();
            retention.execute();
        } finally {
            jdbc.update("UPDATE privacy_settings SET retention_since = ?", installed);
        }
        assertTrue(erased(without));
        assertFalse(erased(recent));
        assertFalse(erased(pool));
        assertTrue(erased(expired));
        assertTrue(erased(withdrawn));
        assertFalse(erased(open));

        // Nobody asked for it, so nobody gets an email
        long request = requestOf(candidateOf(without));
        confirm(request, "NOTIFICATION");
        confirm(request, "IDENTITY");
        assertEquals("COMPLETED", status(request));
        assertEquals(0, events.stream(PrivacyRequestFinishedEvent.class).count());
        assertEquals(204, internal("GET", "/internal/privacy-requests/" + request + "/last-email").statusCode());
    }

    @Test
    void applyingNeedsTheConsentToTheCurrentNotice() throws Exception {
        String job = publishedJob(1);
        HttpResponse<String> refused = submit(job, email(), Map.of("privacyConsent", "false"));
        assertEquals(400, refused.statusCode());
        assertTrue(refused.body().contains("PRIVACY_R1"), refused.body());
        HttpResponse<String> old = submit(job, email(), Map.of("privacyNoticeVersion", "0.9"));
        assertEquals(409, old.statusCode());
        String version = text(send("GET", "/api/v1/public/privacy-notice", null, null), "version");
        assertEquals(201, submit(job, email(), Map.of("privacyNoticeVersion", version)).statusCode());

        HttpResponse<String> imported = upload("/api/v1/candidates/import", recruiter(), Map.of(), "files",
                List.of("sample-cv.pdf"));
        assertEquals(400, imported.statusCode());
        assertTrue(imported.body().contains("PRIVACY_R1"), imported.body());
    }

    @Test
    void settingsAndNoticesAreChecked() throws Exception {
        String admin = token(1, "ADMIN");
        String settings = "/api/v1/privacy/settings";
        String original = "{\"daysWithoutConsent\":30,\"talentPoolMonths\":12,\"requestDueDays\":20}";
        assertEquals(400, send("PUT", settings, admin, original.replace("12", "13")).statusCode());
        assertEquals(400, send("PUT", settings, admin, original.replace("30", "0")).statusCode());
        assertEquals(403, send("PUT", settings, recruiter(), original).statusCode());
        assertEquals(200, send("PUT", settings, admin, original.replace("20", "15")).statusCode());
        assertEquals(15, number(send("GET", settings, admin, null), "requestDueDays"));
        assertEquals(200, send("PUT", settings, admin, original).statusCode());

        String notices = "/api/v1/privacy/notices";
        assertEquals(400, send("POST", notices, admin, "{\"version\":\"2 0\",\"content\":\"New\"}").statusCode());
        assertEquals(400, send("POST", notices, admin, "{\"version\":\"2.0\"}").statusCode());
        assertEquals(201, send("POST", notices, admin, "{\"version\":\"2.0\",\"content\":\"New\"}").statusCode());
        assertEquals(409, send("POST", notices, admin, "{\"version\":\"2.0\",\"content\":\"New\"}").statusCode());
        assertEquals("2.0", text(send("GET", "/api/v1/public/privacy-notice", null, null), "version"));
    }

    private HttpResponse<String> requestLink(String email) throws Exception {
        return send("POST", LINKS, null, "{\"email\":\"" + email + "\"}");
    }

    /** Asks for a link and opens the email; returns the path of the page. */
    private String page(String email) throws Exception {
        jdbc.update("DELETE FROM privacy_links WHERE email = ?", email);
        assertEquals(200, requestLink(email).statusCode());
        Long link = jdbc.queryForObject("SELECT id FROM privacy_links WHERE email = ?", Long.class, email);
        HttpResponse<String> message = internal("/internal/privacy-links/" + link + "/email");
        assertEquals(email, text(message, "recipientEmail"));
        return "/api/v1/public/personal-data/" + text(message, "linkToken");
    }

    private Map<String, byte[]> unzip(String path) throws Exception {
        try (HttpClient client = HttpClient.newHttpClient()) {
            byte[] body = client.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                    .POST(HttpRequest.BodyPublishers.noBody()).build(), HttpResponse.BodyHandlers.ofByteArray()).body();
            Map<String, byte[]> files = new HashMap<>();
            try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(body))) {
                for (ZipEntry entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                    files.put(entry.getName(), zip.readAllBytes());
                }
            }
            return files;
        }
    }

    private long hiredRequest() throws Exception {
        String email = email();
        String application = apply(publishedJob(1), email);
        jdbc.update("UPDATE applications SET status = 'HIRED' WHERE id = ?", Long.valueOf(id(application)));
        expect(send("POST", page(email) + "/erase", null, null), "WAITING_FOR_ADMIN");
        assertFalse(erased(application));
        return requestOf(candidateOf(application));
    }

    private String rejected(String job, Map<String, String> fields) throws Exception {
        String application = apply(job, email(), fields);
        move(application, "CV_SCREENING", "REJECTED");
        return application;
    }

    private void closedDaysAgo(String application, int days) {
        Timestamp time = Timestamp.from(Instant.now().minus(Duration.ofDays(days)));
        jdbc.update("UPDATE applications SET status_changed_at = ? WHERE id = ?", time, Long.valueOf(id(application)));
        jdbc.update("UPDATE candidate_consents SET given_at = ? WHERE candidate_id = ?", time,
                candidateOf(application));
    }

    /** As if the event had arrived from the other service. */
    private void confirm(long request, String service) {
        CandidateErasureConfirmedEvent event = new CandidateErasureConfirmedEvent(request, service);
        consumer.consume(new EventMessage(UUID.randomUUID().toString(), "CandidateErasureConfirmed", 1, Instant.now(),
                "test", event.recordKey(), json.valueToTree(event)));
    }

    private String status(long request) {
        return jdbc.queryForObject("SELECT status FROM privacy_requests WHERE id = ?", String.class, request);
    }

    private long requestOf(long candidate) {
        return jdbc.queryForObject("SELECT MAX(request_id) FROM privacy_request_candidates WHERE candidate_id = ?",
                Long.class, candidate);
    }

    private long candidateOf(String application) {
        return jdbc.queryForObject("SELECT candidate_id FROM applications WHERE id = ?", Long.class,
                Long.valueOf(id(application)));
    }

    private boolean erased(String application) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM candidates WHERE id = ? AND erased_at IS NOT NULL",
                Integer.class, candidateOf(application)) == 1;
    }

    private long storedFiles(List<String> keys) {
        return keys.stream().filter(key -> Files.exists(Path.of(cvDirectory).resolve(key))).count();
    }
}
