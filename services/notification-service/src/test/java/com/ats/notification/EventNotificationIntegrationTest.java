package com.ats.notification;

import com.ats.candidate.application.contract.ApplicationDirectory;
import com.ats.candidate.application.contract.ApplicationInfo;
import com.ats.candidate.application.event.ApplicationStatusChangedEvent;
import com.ats.candidate.application.event.ApplicationSubmittedEvent;
import com.ats.candidate.application.event.CandidateTransferredEvent;
import com.ats.interview.application.contract.BookingEmail;
import com.ats.interview.application.contract.InterviewDirectory;
import com.ats.interview.application.contract.InterviewInfo;
import com.ats.interview.application.event.InterviewBookingInvitedEvent;
import com.ats.interview.application.event.InterviewCancelledEvent;
import com.ats.interview.application.event.InterviewReminderDueEvent;
import com.ats.interview.application.event.InterviewScheduledEvent;
import com.ats.interview.application.event.InterviewSlotsUnsuitableEvent;
import com.ats.job.application.contract.JobDirectory;
import com.ats.job.application.contract.JobInfo;
import com.ats.matching.application.contract.JobInvitationEmail;
import com.ats.matching.application.event.JobInvitationSentEvent;
import com.ats.notification.application.port.out.EmailContents;
import com.ats.notification.application.port.out.EmailGateway;
import com.ats.notification.application.port.out.OutgoingEmail;
import com.ats.notification.application.service.EmailRetryJob;
import com.ats.offer.application.contract.OfferEmail;
import com.ats.offer.application.event.OfferApprovalCompletedEvent;
import com.ats.offer.application.event.OfferApprovalRequestedEvent;
import com.ats.offer.application.event.OfferClosedEvent;
import com.ats.offer.application.event.OfferSentEvent;
import com.ats.organization.application.contract.DepartmentDirectory;
import com.ats.privacy.application.contract.ErasureOrder;
import com.ats.privacy.application.contract.PrivacyAnswerEmail;
import com.ats.privacy.application.contract.PrivacyLinkEmail;
import com.ats.privacy.application.event.CandidateErasureRequestedEvent;
import com.ats.privacy.application.event.PrivacyLinkRequestedEvent;
import com.ats.privacy.application.event.PrivacyRequestDelayedEvent;
import com.ats.privacy.application.event.PrivacyRequestFinishedEvent;
import com.ats.shared.messaging.EventConsumer;
import com.ats.shared.messaging.EventMessage;
import com.ats.shared.messaging.IntegrationEvent;
import com.ats.shared.security.access.AccessGrants;
import com.ats.shared.security.access.AccessGrantsCache;
import com.ats.shared.security.access.AccessGrantsLoader;
import com.ats.shared.security.access.Permissions;
import com.ats.shared.security.jwt.JwtVerifier;
import com.ats.sla.application.contract.SlaAlertEmail;
import com.ats.sla.application.event.SlaAlertRaisedEvent;
import com.ats.user.application.contract.UserAccountContract;
import com.ats.user.application.response.UserResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Every event of SRS 5.3.2 up to the mail server and the portal; the other services are replaced by mocks. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "ats.internal.token=test-internal-token")
class EventNotificationIntegrationTest {

    private static final long APPLICATION = 5;
    private static final long JOB = 3;
    private static final long INTERVIEW = 9;
    private static final long RECRUITER = 11;
    private static final long MANAGER = 12;
    private static final long ADMIN = 1;
    private static final String CANDIDATE_EMAIL = "an@example.com";
    private static final Instant START = Instant.now().plus(Duration.ofMinutes(90));

    @MockitoBean
    private ApplicationDirectory applications;
    @MockitoBean
    private InterviewDirectory interviews;
    @MockitoBean
    private JobDirectory jobs;
    @MockitoBean
    private UserAccountContract users;
    @MockitoBean
    private DepartmentDirectory departments;
    @MockitoBean
    private EmailContents contents;
    @MockitoBean
    private EmailGateway gateway;
    @MockitoBean
    private AccessGrantsCache grantsCache;
    @MockitoBean
    private AccessGrantsLoader grants;

    @Autowired
    private EventConsumer consumer;
    @Autowired
    private EmailRetryJob retryJob;
    @Autowired
    private JdbcTemplate db;
    @Autowired
    private ObjectMapper json;
    @Autowired
    private JwtVerifier jwt;
    @Value("${local.server.port}")
    private int port;

    private final List<OutgoingEmail> sent = new CopyOnWriteArrayList<>();
    private volatile boolean mailServerDown;

    @BeforeEach
    void setUp() {
        db.update("DELETE FROM email_logs");
        db.update("DELETE FROM user_notifications");
        db.update("DELETE FROM outbox_events");
        doAnswer(call -> {
            if (mailServerDown) {
                throw new IllegalStateException("Mail server is down");
            }
            return sent.add(call.getArgument(0));
        }).when(gateway).send(any());
        when(grants.load(any())).thenReturn(Optional.of(new AccessGrants(Set.of("RECRUITER"),
                Set.of(Permissions.NOTIFICATION_VIEW))));
        application("CV_SCREENING");
        interview("SCHEDULED", START);
        when(jobs.findById(JOB)).thenReturn(Optional.of(new JobInfo(JOB, "Backend", 1L, "PUBLISHED", RECRUITER,
                MANAGER, null, true)));
        when(jobs.findById(4L)).thenReturn(Optional.of(new JobInfo(4L, "Data", 1L, "PUBLISHED", 13L, MANAGER, null,
                true)));
        when(departments.findNames(any())).thenReturn(Map.of(1L, "Engineering"));
        for (long id : new long[]{ADMIN, RECRUITER, MANAGER, 13}) {
            when(users.findById(id)).thenReturn(Optional.of(user(id)));
        }
        when(users.findActiveByRole("ADMIN")).thenReturn(List.of(user(ADMIN)));
    }

    @Test
    void anApplicantGetsOneAutoReplyHoweverOftenTheEventIsDelivered() {
        EventMessage event = message(new ApplicationSubmittedEvent(APPLICATION, JOB, 2L, false, Instant.now()));
        consumer.consume(event);
        consumer.consume(event);
        OutgoingEmail email = await(1).getFirst();
        assertEquals(CANDIDATE_EMAIL, email.to());
        assertTrue(email.html().contains("http://localhost:3000/my-applications"), email.html());
        assertEquals(1, count("email_logs"));

        consumer.consume(message(new ApplicationSubmittedEvent(APPLICATION, JOB, 2L, true, Instant.now())));
        assertEquals(1, count("email_logs"), "imported by a recruiter");
    }

    @Test
    void aRejectedCandidateGetsOneLetterAndOnlyWhenInformed() {
        application("REJECTED");
        consume(rejected(false));
        assertEquals(0, count("email_logs"));
        consume(rejected(true));
        await(1);
        consume(rejected(true));
        assertEquals(1, count("email_logs"));
    }

    @Test
    void invitationsAndCancellationsHaveACalendarFile() {
        consume(new InterviewScheduledEvent(INTERVIEW, APPLICATION, "TECHNICAL", false));
        for (OutgoingEmail email : await(2)) {
            OutgoingEmail.Attachment file = email.attachments().stream()
                    .filter(attachment -> attachment.fileName().equals("interview.ics")).findFirst().orElseThrow();
            assertTrue(file.contentType().endsWith("method=REQUEST"));
            String calendar = new String(file.content(), StandardCharsets.UTF_8);
            assertTrue(calendar.contains("UID:interview-9@ats\r\n"), calendar);
            assertTrue(calendar.contains("SUMMARY:Interview: Backend at TestCorp\r\n"), calendar);
            assertTrue(calendar.contains("LOCATION:Room 1\\, floor 2\r\n"), calendar);
        }
        sent.clear();
        interview("CANCELLED", START);
        consume(new InterviewCancelledEvent(INTERVIEW, APPLICATION, "TECHNICAL", true));
        for (OutgoingEmail email : await(2)) {
            assertTrue(email.html().contains("Interviewer is ill"), email.html());
            assertTrue(new String(email.attachments().getFirst().content(), StandardCharsets.UTF_8)
                    .contains("METHOD:CANCEL\r\n"));
        }
    }

    @Test
    void remindersAreOnlySentForTheTimeThatIsStillValid() {
        consume(new InterviewReminderDueEvent(INTERVIEW, APPLICATION, 2));
        assertEquals(List.of(CANDIDATE_EMAIL, "tech@example.com"), await(2).stream().map(OutgoingEmail::to).sorted()
                .toList());
        assertTrue(sent.getFirst().subject().endsWith("in 2 hours"), sent.getFirst().subject());

        interview("SCHEDULED", START.plus(Duration.ofDays(2)));
        consume(new InterviewReminderDueEvent(INTERVIEW, APPLICATION, 2));
        interview("CANCELLED", START);
        consume(new InterviewReminderDueEvent(INTERVIEW, APPLICATION, 2));
        assertEquals(2, count("email_logs"));
    }

    @Test
    void aFailedOfferEmailIsSentAgainWithANewLinkAndNothingConfidentialIsStored() {
        mailServerDown = true;
        when(contents.offer(7L)).thenReturn(Optional.of(offer("first-token", null)));
        consume(new OfferSentEvent(7L, APPLICATION, JOB));
        awaitStatus("PENDING", 1);
        String stored = db.queryForObject("SELECT body_html FROM email_logs", String.class);
        assertFalse(stored.contains("first-token") || stored.contains("45,000,000") || stored.contains("bonus"),
                stored);

        mailServerDown = false;
        when(contents.offer(7L)).thenReturn(Optional.of(offer("second-token", null)));
        retryLater();
        OutgoingEmail email = await(1).getFirst();
        assertTrue(email.html().contains("http://localhost:3000/offers/second-token"), email.html());
        assertTrue(email.html().contains("45,000,000 VND"), email.html());
        awaitStatus("SENT", 2);
    }

    @Test
    void anEmailThatIsNoLongerNeededIsNotSentAgain() {
        mailServerDown = true;
        consume(new InterviewScheduledEvent(INTERVIEW, APPLICATION, "TECHNICAL", false));
        awaitStatus("PENDING", 1);
        interview("CANCELLED", START);
        mailServerDown = false;
        retryLater();
        awaitStatus("SKIPPED", 1);
        assertTrue(sent.isEmpty());
    }

    @Test
    void adminsSeeInThePortalThatAnEmailFailedForGood() throws Exception {
        mailServerDown = true;
        consume(new ApplicationSubmittedEvent(APPLICATION, JOB, 2L, false, Instant.now()));
        for (int attempt = 1; attempt <= 4; attempt++) {
            awaitStatus(attempt == 4 ? "FAILED" : "PENDING", attempt);
            retryLater();
        }
        await(() -> count("user_notifications") == 1);
        assertEquals(1, unread(ADMIN));
        assertEquals(0, unread(RECRUITER));
        long id = db.queryForObject("SELECT id FROM user_notifications", Long.class);
        assertEquals(404, send("POST", "/" + id + "/read", RECRUITER).statusCode());
        assertEquals(200, send("POST", "/" + id + "/read", ADMIN).statusCode());
        assertEquals(0, unread(ADMIN));
        assertTrue(send("GET", "?unreadOnly=true", ADMIN).body().contains("\"items\":[]")
                || !send("GET", "?unreadOnly=true", ADMIN).body().contains("EMAIL_FAILED"));
        assertTrue(send("GET", "", ADMIN).body().contains("\"read\":true"));
    }

    @Test
    void staffAreToldByEmailAndInThePortal() throws Exception {
        consume(new OfferClosedEvent(7L, APPLICATION, JOB, "ACCEPTED"));
        await(3);
        assertEquals(1, unread(RECRUITER));
        assertEquals(1, unread(MANAGER));
        assertTrue(send("GET", "", MANAGER).body().contains("An accepted the offer for Backend."));

        consume(new OfferClosedEvent(7L, APPLICATION, JOB, "EXPIRED"));
        await(5);
        consume(new OfferApprovalCompletedEvent(7L, APPLICATION, JOB, false));
        consume(new InterviewSlotsUnsuitableEvent(6L, APPLICATION, "TECHNICAL"));
        await(7);
        assertEquals(4, unread(RECRUITER));
        assertEquals(1, unread(MANAGER));

        consume(new CandidateTransferredEvent(2L, 4L, JOB, APPLICATION, 4L, "11", Instant.now()));
        await(8);
        assertTrue(send("GET", "", 13).body()
                .contains("Candidate An has been transferred from Backend to Data by User 11."));

        when(contents.slaAlert(8L)).thenReturn(Optional.of(new SlaAlertEmail(8L, APPLICATION, "hr@example.com",
                "HR Director", "Backend", "ESCALATION", "An has been in CV Screening for 3 days.")));
        consume(new SlaAlertRaisedEvent(8L, APPLICATION, JOB, "CV_SCREENING", "ESCALATION", null));
        await(9);
        consume(new PrivacyRequestDelayedEvent(20L, List.of("IDENTITY")));
        await(10);
        assertEquals(1, unread(ADMIN));
    }

    @Test
    void approversGetTheirLinkAndTheRecruiterKnowsWhenTheyAreLate() throws Exception {
        when(contents.offerApproval(7L, 70L)).thenReturn(Optional.of(offer("approve-me", "Above the salary range")));
        consume(new OfferApprovalRequestedEvent(7L, APPLICATION, JOB, 70L, false));
        OutgoingEmail email = await(1).getFirst();
        assertTrue(email.html().contains("http://localhost:3000/offer-approvals/approve-me"), email.html());
        assertTrue(email.html().contains("30,000,000 VND to 40,000,000 VND"), email.html());
        consume(new OfferApprovalRequestedEvent(7L, APPLICATION, JOB, 70L, true));
        await(3);
        assertEquals(1, unread(RECRUITER));
        assertEquals(0, db.queryForObject("SELECT COUNT(*) FROM email_logs WHERE body_html LIKE '%000,000%'"
                + " OR body_html LIKE '%approve-me%'", Integer.class));
    }

    @Test
    void linksForCandidatesOpenTheRightPages() {
        when(contents.booking(6L)).thenReturn(Optional.of(new BookingEmail(6L, APPLICATION, CANDIDATE_EMAIL, "An",
                "book", "Backend", "TECHNICAL", START)));
        when(contents.jobInvitation(6L)).thenReturn(Optional.of(new JobInvitationEmail(6L, CANDIDATE_EMAIL, "An", 4L,
                "Data")));
        when(contents.privacyLink(6L)).thenReturn(Optional.of(new PrivacyLinkEmail(CANDIDATE_EMAIL, "mine", START)));
        consume(new InterviewBookingInvitedEvent(6L, APPLICATION, "TECHNICAL"));
        consume(new JobInvitationSentEvent(6L));
        consume(new PrivacyLinkRequestedEvent(6L));
        String all = String.join("", await(3).stream().map(OutgoingEmail::html).toList());
        for (String path : List.of("/interview-bookings/book", "/careers/4", "/personal-data/mine")) {
            assertTrue(all.contains("http://localhost:3000" + path + "\""), path);
        }
    }

    @Test
    void anErasedCandidateLeavesNoTraceAndTheLastEmailForgetsTheAddress() {
        consume(new ApplicationSubmittedEvent(APPLICATION, JOB, 2L, false, Instant.now()));
        consume(new InterviewSlotsUnsuitableEvent(6L, APPLICATION, "TECHNICAL"));
        await(2);
        awaitStatus("SENT", 1);
        when(contents.erasure(20L)).thenReturn(Optional.of(new ErasureOrder(20L, CANDIDATE_EMAIL, List.of(2L),
                List.of(APPLICATION))));
        consume(new CandidateErasureRequestedEvent(20L, List.of("IDENTITY")));
        assertEquals(0, count("outbox_events"), "not asked for this service");
        consume(new CandidateErasureRequestedEvent(20L, List.of("NOTIFICATION")));
        assertEquals(0, count("user_notifications"));
        assertEquals(2, count("email_logs"), "the audit keeps type, time and status");
        assertEquals(0, db.queryForObject("SELECT COUNT(*) FROM email_logs WHERE recipient IS NOT NULL OR subject IS"
                + " NOT NULL OR body_html IS NOT NULL", Integer.class));
        assertTrue(db.queryForObject("SELECT message FROM outbox_events", String.class)
                .contains("\"service\":\"NOTIFICATION\""));

        when(contents.privacyAnswer(20L)).thenReturn(Optional.of(new PrivacyAnswerEmail(20L, CANDIDATE_EMAIL, "DONE",
                "Your personal data has been removed from our recruitment system.")));
        consume(new PrivacyRequestFinishedEvent(20L, "DONE"));
        await(3);
        await(() -> db.queryForObject("SELECT COUNT(*) FROM email_logs WHERE status = 'SENT'", Integer.class) == 3);
        retryJob.run();
        verify(contents).privacyAnswerSent(20L);
        assertNull(db.queryForObject("SELECT recipient FROM email_logs WHERE email_type = 'PRIVACY_ANSWER'",
                String.class));
    }

    @Test
    void identityServiceAsksForAccountEmailsDirectly() throws Exception {
        String body = "{\"type\":\"PASSWORD_RESET\",\"email\":\"an@example.com\",\"fullName\":\"An\","
                + "\"linkToken\":\"reset-me\",\"expiresAt\":\"2027-01-01T00:00:00Z\"}";
        assertEquals(401, accountEmail(body, "wrong").statusCode());
        assertEquals(202, accountEmail(body, "test-internal-token").statusCode());
        assertTrue(await(1).getFirst().html().contains("/reset-password?token=reset-me"));
        assertFalse(db.queryForObject("SELECT body_html FROM email_logs", String.class).contains("reset-me"));
    }

    // ---------------------------------------------------------------- helpers

    private void consume(IntegrationEvent event) {
        consumer.consume(message(event));
    }

    private EventMessage message(IntegrationEvent event) {
        return new EventMessage(UUID.randomUUID().toString(), IntegrationEvent.typeOf(event.getClass()), 1,
                Instant.now(), "test", event.recordKey(), json.valueToTree(event));
    }

    private static ApplicationStatusChangedEvent rejected(boolean informed) {
        return new ApplicationStatusChangedEvent(APPLICATION, JOB, 2L, "CV_SCREENING", "REJECTED", null, "11",
                Instant.now(), informed);
    }

    private void application(String status) {
        when(applications.findById(APPLICATION)).thenReturn(Optional.of(new ApplicationInfo(APPLICATION, "APP-2026-5",
                JOB, 2L, "An", CANDIDATE_EMAIL, null, null, status, status, Instant.now(), null, null)));
    }

    private void interview(String status, Instant start) {
        when(interviews.findById(INTERVIEW)).thenReturn(Optional.of(new InterviewInfo(INTERVIEW, APPLICATION, JOB, 2L,
                "TECHNICAL", status, start, 60, "Room 1, floor 2", "Tech Lead", "tech@example.com", null, null, null,
                null, null, null, "Interviewer is ill")));
    }

    private static OfferEmail offer(String token, String approvalReason) {
        return new OfferEmail(7L, APPLICATION, approvalReason == null ? CANDIDATE_EMAIL : "director@example.com",
                "Recipient", token, "An", "Backend", "Platform", new BigDecimal("45000000.00"), "VND",
                LocalDate.of(2027, 2, 1), START, "Includes a bonus", "Internal", new BigDecimal("30000000"),
                new BigDecimal("40000000"), "VND", approvalReason);
    }

    private static UserResponse user(long id) {
        return new UserResponse(id, 1L, "User " + id, "user" + id + "@example.com", null, "RECRUITER", "LOCAL", null,
                UserAccountContract.ACTIVE_STATUS, Instant.EPOCH, Instant.EPOCH, "x", "x", true);
    }

    private List<OutgoingEmail> await(int emails) {
        await(() -> sent.size() >= emails);
        assertEquals(emails, sent.size());
        return sent;
    }

    private void awaitStatus(String status, int attempts) {
        await(() -> db.queryForObject("SELECT COUNT(*) FROM email_logs WHERE status <> ? OR attempts <> ?",
                Integer.class, status, attempts) == 0);
    }

    private static void await(BooleanSupplier condition) {
        long end = System.nanoTime() + Duration.ofSeconds(5).toNanos();
        while (!condition.getAsBoolean()) {
            assertTrue(System.nanoTime() < end, "not within 5 seconds");
            try {
                Thread.sleep(20);
            } catch (InterruptedException ex) {
                throw new IllegalStateException(ex);
            }
        }
    }

    private void retryLater() {
        db.update("UPDATE email_logs SET next_attempt_at = CURRENT_TIMESTAMP - INTERVAL '1' HOUR"
                + " WHERE status = 'PENDING'");
        retryJob.run();
    }

    private int count(String table) {
        return db.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class);
    }

    private int unread(long userId) throws Exception {
        String body = send("GET", "/unread-count", userId).body();
        return Integer.parseInt(body.replaceAll(".*\"count\":(\\d+).*", "$1"));
    }

    private HttpResponse<String> send(String method, String path, long userId) throws Exception {
        String input = encode("{\"alg\":\"HS256\",\"typ\":\"JWT\"}") + "." + encode(("{\"iss\":\"ats-auth-service\","
                + "\"sub\":\"%d\",\"roles\":[\"RECRUITER\"],\"typ\":\"access\",\"exp\":%d}").formatted(userId,
                Instant.now().plusSeconds(600).getEpochSecond()));
        return request(HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1/notifications" + path))
                .method(method, HttpRequest.BodyPublishers.noBody())
                .header("Authorization", "Bearer " + input + "." + jwt.sign(input)));
    }

    private HttpResponse<String> accountEmail(String body, String internalToken) throws Exception {
        return request(HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/internal/account-emails"))
                .POST(HttpRequest.BodyPublishers.ofString(body)).header("Content-Type", "application/json")
                .header("X-Internal-Token", internalToken));
    }

    private static HttpResponse<String> request(HttpRequest.Builder request) throws Exception {
        try (HttpClient client = HttpClient.newHttpClient()) {
            return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
        }
    }

    private static String encode(String value) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }
}
