package com.ats;

import com.ats.support.Workbooks;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

import java.io.InputStream;
import java.net.http.HttpResponse;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import static com.ats.support.AtsClient.ADMIN_ID;
import static com.ats.support.AtsClient.call;
import static com.ats.support.AtsClient.email;
import static com.ats.support.AtsClient.eventually;
import static com.ats.support.AtsClient.linkToken;
import static com.ats.support.AtsClient.open;
import static com.ats.support.AtsClient.send;
import static com.ats.support.AtsClient.token;
import static com.ats.support.AtsClient.upload;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The whole recruitment across the three services, the broker, the mail server and the gateway. */
class RecruitmentSystemTest {

    /** Makes the addresses of every run different: the tests can be repeated on the same stack. */
    private static final String RUN = Long.toString(System.currentTimeMillis(), 36);
    private static final String RECRUITER_EMAIL = "recruiter-" + RUN + "@example.com";
    private static final String MANAGER_EMAIL = "manager-" + RUN + "@example.com";
    private static final String HR_EMAIL = "hr-" + RUN + "@example.com";

    private static String admin;
    private static String recruiter;
    private static String manager;
    private static long managerId;
    private static long departmentId;

    @BeforeAll
    static void staff() throws Exception {
        admin = token(ADMIN_ID, "ADMIN");
        departmentId = call("POST", "/api/v1/departments", admin, "{\"name\":\"Engineering " + RUN + "\"}").path("id")
                .asLong();
        recruiter = token(user("Rita Recruiter", RECRUITER_EMAIL, "RECRUITER"), "RECRUITER");
        managerId = user("Max Manager", MANAGER_EMAIL, "HIRING_MANAGER");
        manager = token(managerId, "HIRING_MANAGER");
        call("PUT", "/api/v1/offer-policy", admin, "{\"hrDirectorEmail\":\"" + HR_EMAIL
                + "\",\"defaultValidityDays\":5,\"limits\":{\"VND\":30000000}}");
        if (!call("GET", "/api/v1/interview-templates?active=true", recruiter, null).toString().contains("\"id\":")) {
            upload("/api/v1/interview-templates", admin, Map.of(), "file", "template.xlsx",
                    Workbooks.emptyTemplate());
        }
    }

    @Test
    void fromTheApplicationToTheAcceptedOffer() throws Exception {
        long job = publishedJob();
        String candidate = "hired-" + RUN + "@example.com";
        String application = "/api/v1/applications/" + apply(job, candidate);
        email(candidate, "Application Received");

        move(application, "CV_SCREENING", "CV_PASSED");
        String panel = "panel-" + RUN + "@example.com";
        call("POST", "/api/v1/interview-slots", recruiter, """
                {"jobId":%d,"round":"TECHNICAL","interviewerName":"Panel","interviewerEmail":"%s","slotMinutes":60,
                 "location":"Room 1","startTimes":["%s"]}
                """.formatted(job, panel, workday().toInstant()));
        call("POST", "/api/v1/interview-invitations", recruiter,
                "{\"jobId\":%d,\"round\":\"TECHNICAL\",\"applicationIds\":[%s]}".formatted(job, id(application)));
        String booking = "/api/v1/public/interview-bookings/"
                + linkToken(email(candidate, "Choose your interview time"), "/interview-bookings/");
        long slot = open("GET", booking, null).path("slots").get(0).path("id").asLong();
        open("POST", booking, "{\"slotId\":" + slot + "}");
        assertEquals("interview.ics", email(candidate, "Interview Invitation").path("Attachments").get(0)
                .path("FileName").asString());
        email(panel, "Interview");

        long interview = call("GET", "/api/v1/interviews?applicationId=" + id(application), recruiter, null)
                .path("items").get(0).path("id").asLong();
        Map<String, Object> notes = new LinkedHashMap<>();
        notes.put("Interviewer Name:", "Panel");
        notes.put("Interview Date:", LocalDate.now());
        notes.put("Result (Pass/Fail):", "Pass");
        notes.put("Evaluation Score (1-10):", 8);
        notes.put("Comments:", "Good SQL");
        upload("/api/v1/interviews/" + interview + "/notes", recruiter, Map.of(), "file", "notes.xlsx",
                Workbooks.keyValue(notes));
        call("POST", "/api/v1/interviews", recruiter, """
                {"round":"HIRING_MANAGER","candidates":[{"applicationId":%s,"scheduledAt":"%s"}]}
                """.formatted(id(application), workday().plusHours(4).toInstant()));
        email(MANAGER_EMAIL, "Interview");
        call("POST", application + "/hm-decision", manager, "{\"decision\":\"APPROVE\",\"teamId\":" + departmentId
                + "}");

        // Above the salary range of the job: the HR director has to approve as well
        String offer = "/api/v1/offers/" + call("POST", application + "/offers", recruiter, """
                {"baseSalary":60000000,"currency":"VND","startDate":"%s","validityDays":5,"candidateNotes":"Welcome"}
                """.formatted(LocalDate.now().plusDays(30))).path("id").asLong();
        call("POST", offer + "/submit", recruiter, null);
        approve(MANAGER_EMAIL);
        approve(HR_EMAIL);
        email(RECRUITER_EMAIL, "Offer approved");
        call("POST", offer + "/send", recruiter, null);
        JsonNode offerEmail = email(candidate, "Your offer for");
        assertTrue(offerEmail.path("HTML").asString().contains("60,000,000 VND"));
        open("POST", "/api/v1/public/offers/" + linkToken(offerEmail, "/offers/"), "{\"accepted\":true}");
        assertEquals("HIRED", call("GET", application, recruiter, null).path("status").asString());
        email(RECRUITER_EMAIL, "Offer accepted");
        email(MANAGER_EMAIL, "Offer accepted");
        assertEquals(1, call("GET", "/api/v1/notifications/unread-count", manager, null).path("count").asInt());

        // The history of emails tells neither the salary nor a link
        JsonNode logs = call("GET", "/api/v1/email-logs?size=50&applicationId=" + id(application), admin, null)
                .path("items");
        assertTrue(logs.size() >= 10, logs.toString());
        for (JsonNode log : logs) {
            String details = call("GET", "/api/v1/email-logs/" + log.path("id").asLong(), admin, null).toString();
            assertFalse(details.contains("60,000,000") || details.matches("(?s).*/offers/[\\w-]{20,}.*"), details);
        }
    }

    @Test
    void aRejectedCandidateAsksToBeForgotten() throws Exception {
        String candidate = "erased-" + RUN + "@example.com";
        String application = "/api/v1/applications/" + apply(publishedJob(), candidate);
        move(application, "CV_SCREENING", "REJECTED");
        email(candidate, "Application Update");

        open("POST", "/api/v1/public/personal-data/links", "{\"email\":\"" + candidate + "\"}");
        String link = "/api/v1/public/personal-data/"
                + linkToken(email(candidate, "Your personal data at"), "/personal-data/");
        open("POST", link + "/erase", null);
        email(candidate, "Your request about your personal data");

        eventually("email log without the candidate", () -> {
            String logs = call("GET", "/api/v1/email-logs?applicationId=" + id(application), admin, null).toString();
            return logs.contains("REJECTION") && !logs.contains(candidate) ? Optional.of(logs) : Optional.empty();
        });
    }

    @Test
    void theGatewayHidesWhatIsInternal() throws Exception {
        assertEquals(404, send("GET", "/internal/users/1", null, null).statusCode());
        assertEquals(404, send("GET", "/actuator/prometheus", null, null).statusCode());
        assertEquals(401, send("GET", "/api/v1/users", null, null).statusCode());
        assertEquals(200, send("GET", "/api/v1/failed-events", admin, null).statusCode());
        assertEquals(200, send("GET", "/api/v1/email-templates", admin, null).statusCode());
    }

    /** The bucket in Redis belongs to the signed-in user, so the other tests are not affected. */
    @Test
    void sendingApplicationsLikeASpammerIsStopped() throws Exception {
        HttpResponse<String> response = null;
        for (int attempt = 0; attempt < 10 && (response == null || response.statusCode() != 429); attempt++) {
            response = send("POST", "/api/v1/public/jobs/999999/applications", recruiter, "{}");
        }

        assertEquals(429, response.statusCode());
        assertTrue(Integer.parseInt(response.headers().firstValue("Retry-After").orElseThrow()) <= 12);
        assertTrue(response.body().contains("\"result\":\"NG\""), response.body());
        assertEquals(200, send("GET", "/api/v1/jobs", recruiter, null).statusCode());
    }

    // ---------------------------------------------------------------- helpers

    private static long user(String name, String email, String role) throws Exception {
        return call("POST", "/api/v1/users/external", admin, """
                {"departmentId":%d,"fullName":"%s","email":"%s","role":"%s","authProvider":"KEYCLOAK",
                 "externalSubjectId":"%s"}
                """.formatted(departmentId, name, email, role, email)).path("id").asLong();
    }

    private static long publishedJob() throws Exception {
        long job = call("POST", "/api/v1/jobs", recruiter, """
                {"title":"Java Developer","departmentId":%d,"employmentType":"FULL_TIME","positionsCount":1,
                 "description":"<p>Build the ATS</p>","skillIds":[1],"hiringManagerId":%d,
                 "requiresApproval":false,"salaryMin":20000000,"salaryMax":50000000}
                """.formatted(departmentId, managerId)).path("id").asLong();
        call("POST", "/api/v1/jobs/" + job + "/publish", recruiter, null);
        return job;
    }

    private static long apply(long job, String email) throws Exception {
        try (InputStream cv = RecruitmentSystemTest.class.getResourceAsStream("/cv/sample-cv.pdf")) {
            return upload("/api/v1/public/jobs/" + job + "/applications", null,
                    Map.of("fullName", "Test Candidate", "email", email, "privacyConsent", "true"), "cv", "cv.pdf",
                    cv.readAllBytes()).path("applicationId").asLong();
        }
    }

    private static void move(String application, String... stages) throws Exception {
        for (String stage : stages) {
            call("POST", application + "/move", recruiter, "{\"toStatus\":\"" + stage + "\",\"note\":\"Test\"}");
        }
    }

    private static void approve(String approver) throws Exception {
        open("POST", "/api/v1/public/offer-approvals/" + linkToken(email(approver, "Offer approval"),
                "/offer-approvals/"), "{\"decision\":\"APPROVE\"}");
    }

    /** 09:00 in Vietnam, two or more days from now, not at the weekend. */
    private static ZonedDateTime workday() {
        ZonedDateTime day = LocalDate.now().plusDays(2).atTime(9, 0).atZone(ZoneId.of("Asia/Ho_Chi_Minh"));
        while (day.getDayOfWeek() == DayOfWeek.SATURDAY || day.getDayOfWeek() == DayOfWeek.SUNDAY) {
            day = day.plusDays(1);
        }
        return day;
    }

    private static String id(String path) {
        return path.substring(path.lastIndexOf('/') + 1);
    }
}
