package com.ats;

import com.ats.notification.application.port.out.OutgoingEmail;
import com.ats.support.IntegrationTestSupport;
import com.ats.support.RecordingEmailGateway;
import com.ats.support.Workbooks;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockMultipartFile;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Automated email over HTTP: auto-reply, interview invitations with attachments, interview results, decision
 * batches, actionable email to the hiring manager, templates and the email audit log.
 */
@SpringBootTest
@AutoConfigureMockMvc
class NotificationIntegrationTest extends IntegrationTestSupport {

    private static final Pattern ACTION_LINK = Pattern.compile("/hm-actions/([A-Za-z0-9_-]+)\\?decision=APPROVE");

    @Autowired
    private RecordingEmailGateway mailbox;

    private String email(String name) {
        return name + "-" + run + "@example.com";
    }

    private String awaitLog(String admin, long applicationId, String type, String status) throws Exception {
        Instant deadline = Instant.now().plus(Duration.ofSeconds(10));
        while (true) {
            String json = ok(as(admin, get("/api/v1/email-logs")).param("applicationId", String.valueOf(applicationId))
                    .param("type", type).param("status", status));
            if (((Number) JsonPath.read(json, "$.data.totalElements")).intValue() > 0 || Instant.now().isAfter(deadline)) {
                return json;
            }
            Thread.sleep(50);
        }
    }

    @Test
    void automatedEmails() throws Exception {
        String admin = token(993, "ADMIN");
        long recruiterId = user(admin, "Mail Recruiter", "RECRUITER");
        long managerId = user(admin, "Mail Manager", "HIRING_MANAGER");
        String recruiter = token(recruiterId, "RECRUITER");
        String manager = token(managerId, "HIRING_MANAGER");
        String managerEmail = "mail.manager-" + run + "@ats.dev";
        long jobId = publishedJob(recruiter, "Mail Job", department(admin, "Mail Dept"), managerId, javaSkill(recruiter));

        // UC-01.3 auto-reply, logged with the template version (BRULE-07)
        long first = apply(jobId, email("first"));
        OutgoingEmail autoReply = mailbox.await(mail -> mail.to().equals(email("first")));
        assertTrue(autoReply.subject().startsWith("✓ Application Received – Mail Job " + run + " at TestCorp"),
                autoReply.subject());
        assertTrue(autoReply.html().contains("Under Review") && autoReply.html().contains("/applications/" + first));
        assertTrue(autoReply.text().contains("Track Your Application"));
        String autoReplyLog = awaitLog(admin, first, "AUTO_REPLY", "SENT");
        assertEquals(1, ((Number) JsonPath.read(autoReplyLog, "$.data.items[0].templateVersion")).intValue());
        mvc.perform(as(recruiter, get("/api/v1/email-logs"))).andExpect(status().isForbidden());
        mvc.perform(as(recruiter, get("/api/v1/email-logs")).param("applicationId", String.valueOf(first)))
                .andExpect(jsonPath("$.data.items[*].type", hasItem("AUTO_REPLY")));

        // UC-02.11 invitations: the candidate, and the interviewer with the CV and the Interview Notes template
        ok(multipart("/api/v1/interview-templates")
                .file(new MockMultipartFile("file", "Interview Notes.xlsx", XLSX, Workbooks.emptyTemplate()))
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin));
        moveTo(recruiter, first, "CV_SCREENING", "CV_PASSED");
        String interviewer = email("interviewer");
        String when = OffsetDateTime.now(ZoneOffset.ofHours(7)).plusDays(3).withHour(9).withMinute(30).withSecond(0)
                .withNano(0).toString();
        long interviewId = id(ok(as(recruiter, post("/api/v1/interviews")).content("""
                {"round": "TECHNICAL", "candidates": [{"applicationId": %d, "scheduledAt": "%s"}],
                 "durationMinutes": 60, "location": "https://meet.google.com/abc", "interviewerName": "Panel One",
                 "interviewerEmail": "%s"}
                """.formatted(first, when, interviewer))), "$.data[0].id");
        OutgoingEmail invite = mailbox.await(mail -> mail.to().equals(email("first"))
                && mail.subject().startsWith("Interview Invitation"));
        assertTrue(invite.html().contains("09:30 (GMT+7)") && invite.html().contains("https://meet.google.com/abc"));
        OutgoingEmail panel = mailbox.await(mail -> mail.to().equals(interviewer));
        assertEquals(List.of("cv.docx", "Interview Notes.xlsx"),
                panel.attachments().stream().map(OutgoingEmail.Attachment::fileName).toList());
        assertTrue(panel.html().contains("Dear Panel One"));

        // UC-02.14 interview results (batch, background)
        Map<String, Object> notes = new LinkedHashMap<>();
        notes.put("Interviewer Name:", "Panel One");
        notes.put("Interview Date:", LocalDate.now().plusDays(3));
        notes.put("Result (Pass/Fail):", "Pass");
        notes.put("Evaluation Score (1-10):", 9);
        notes.put("Comments:", "Excellent");
        ok(multipart("/api/v1/interviews/{id}/notes", interviewId)
                .file(new MockMultipartFile("file", "notes.xlsx", XLSX, Workbooks.keyValue(notes)))
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiter));
        mvc.perform(as(recruiter, post("/api/v1/notifications/interview-results"))
                        .content("{\"interviewIds\": [" + interviewId + ", 999999]}"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.data.queued").value(1))
                .andExpect(jsonPath("$.data.skipped[0].id").value(999999));
        OutgoingEmail result = mailbox.await(mail -> mail.to().equals(email("first"))
                && mail.subject().startsWith("Interview Result"));
        assertTrue(result.html().contains("passed"));

        // UC-03.1 actionable email; the stored copy has no usable link
        long second = apply(jobId, email("second"));
        moveTo(recruiter, second, "CV_SCREENING");
        mvc.perform(as(manager, post("/api/v1/notifications/hm-profile-share"))
                        .content("{\"applicationId\": " + second + "}"))
                .andExpect(status().isForbidden());
        ok(as(recruiter, post("/api/v1/notifications/hm-profile-share"))
                .content("{\"applicationId\": " + second + ", \"message\": \"Strong Java profile\"}"));
        OutgoingEmail share = mailbox.await(mail -> mail.to().equals(managerEmail)
                && mail.subject().startsWith("Candidate for review"));
        Matcher link = ACTION_LINK.matcher(share.html());
        assertTrue(link.find(), share.html());
        String token = link.group(1);
        String shareLog = awaitLog(admin, second, "HM_PROFILE_SHARE", "SENT");
        long shareLogId = id(shareLog, "$.data.items[0].id");
        mvc.perform(as(admin, get("/api/v1/email-logs/{id}", shareLogId)))
                .andExpect(jsonPath("$.data.body", containsString("[link removed]")))
                .andExpect(jsonPath("$.data.body", not(containsString(token))));

        mvc.perform(get("/api/v1/public/hm-actions/{token}", token))
                .andExpect(jsonPath("$.data.usable").value(true))
                .andExpect(jsonPath("$.data.candidateName").value("Candidate " + email("second")));
        mvc.perform(get("/api/v1/public/hm-actions/{token}", "wrong-token")).andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/public/hm-actions/{token}", token).contentType("application/json")
                        .content("{\"decision\": \"REJECT\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/v1/public/hm-actions/{token}", token).contentType("application/json")
                        .content("{\"decision\": \"REJECT\", \"comment\": \"Needs more backend depth\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.decision").value("REJECT"))
                .andExpect(jsonPath("$.data.usable").value(false));
        mvc.perform(as(recruiter, get("/api/v1/applications/{id}", second)))
                .andExpect(jsonPath("$.data.status").value("REJECTED"))
                .andExpect(jsonPath("$.data.notes[0].authorId").value(managerId));
        mvc.perform(post("/api/v1/public/hm-actions/{token}", token).contentType("application/json")
                        .content("{\"decision\": \"APPROVE\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.data.rule").value("EMAIL_R2"));

        // UC-01.5 rejection letter on rejection; UC-02.17 does not send it twice
        mailbox.await(mail -> mail.to().equals(email("second")) && mail.subject().startsWith("Update on your"));
        awaitLog(admin, second, "REJECTION", "SENT");
        mvc.perform(as(recruiter, post("/api/v1/notifications/decisions")).content("""
                {"applicationIds": [%d, %d], "decision": "REJECTION"}
                """.formatted(second, first)))
                .andExpect(jsonPath("$.data.queued").value(0))
                .andExpect(jsonPath("$.data.skipped[0].reason").value("Rejection letter already sent"))
                .andExpect(jsonPath("$.data.skipped[1].reason").value("Candidate is not rejected"));
        mvc.perform(as(recruiter, post("/api/v1/notifications/decisions")).content("""
                {"applicationIds": [%d], "decision": "PROGRESSION", "message": "See you in round 3!"}
                """.formatted(first)))
                .andExpect(jsonPath("$.data.queued").value(1));
        OutgoingEmail progression = mailbox.await(mail -> mail.to().equals(email("first"))
                && mail.html().contains("See you in round 3!"));
        assertTrue(progression.html().contains("Technical Interview"));

        // Cancelling the interview informs the interviewer and the candidate
        ok(as(recruiter, post("/api/v1/interviews")).content("""
                {"round": "TECHNICAL", "candidates": [{"applicationId": %d, "scheduledAt": "%s"}],
                 "interviewerName": "Panel One", "interviewerEmail": "%s"}
                """.formatted(first, when, interviewer)));
        long secondRound = id(ok(as(recruiter, get("/api/v1/interviews")).param("applicationId", String.valueOf(first))
                .param("status", "SCHEDULED")), "$.data.items[0].id");
        ok(as(recruiter, post("/api/v1/interviews/{id}/cancel", secondRound)).content("{\"reason\": \"Panel sick\"}"));
        mailbox.await(mail -> mail.to().equals(interviewer) && mail.subject().startsWith("Interview cancelled"));
        mailbox.await(mail -> mail.to().equals(email("first")) && mail.html().contains("Panel sick"));

        // UC-04.4 templates: admin only, known variables only, new version used by the next email
        String original = ok(as(admin, get("/api/v1/email-templates/{type}", "AUTO_REPLY")));
        mvc.perform(as(recruiter, put("/api/v1/email-templates/{type}", "AUTO_REPLY"))
                        .content("{\"subject\": \"x\", \"bodyHtml\": \"y\", \"active\": true}"))
                .andExpect(status().isForbidden());
        mvc.perform(as(admin, put("/api/v1/email-templates/{type}", "AUTO_REPLY"))
                        .content("{\"subject\": \"Thanks {{candidateName}}\", \"bodyHtml\": \"{{salary}}\", \"active\": true}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.data.rule").value("EMAIL_R1"));
        mvc.perform(as(admin, put("/api/v1/email-templates/{type}", "AUTO_REPLY")).content("""
                {"subject": "We got it, {{candidateName}}", "bodyHtml": "<p>{{jobTitle}} / {{applicationCode}}</p>",
                 "active": true}
                """))
                .andExpect(jsonPath("$.data.version").value(2));
        mvc.perform(as(recruiter, post("/api/v1/email-templates/{type}/preview", "AUTO_REPLY")).content("{}"))
                .andExpect(jsonPath("$.data.subject").value("We got it, Nguyen Van A"));
        long third = apply(jobId, email("third"));
        mailbox.await(mail -> mail.to().equals(email("third")) && mail.subject().equals("We got it, Candidate "
                + email("third")));
        assertEquals(2, ((Number) JsonPath.read(awaitLog(admin, third, "AUTO_REPLY", "SENT"),
                "$.data.items[0].templateVersion")).intValue());
        ok(as(admin, put("/api/v1/email-templates/{type}", "AUTO_REPLY")).content("""
                {"subject": %s, "bodyHtml": %s, "active": true}
                """.formatted(quote(JsonPath.read(original, "$.data.subject")),
                quote(JsonPath.read(original, "$.data.bodyHtml")))));

        // BRULE-15: a failed delivery stays PENDING with the next attempt planned
        mailbox.failFor(email("fourth"));
        long fourth = apply(jobId, email("fourth"));
        String failed = awaitLog(admin, fourth, "AUTO_REPLY", "PENDING");
        mvc.perform(as(admin, get("/api/v1/email-logs")).param("applicationId", String.valueOf(fourth)))
                .andExpect(jsonPath("$.data.items[0].attempts").value(1))
                .andExpect(jsonPath("$.data.items[0].lastError").value("SMTP 550 mailbox unavailable"))
                .andExpect(jsonPath("$.data.items[0].nextAttemptAt").exists());
        mvc.perform(as(admin, post("/api/v1/email-logs/{id}/retry", id(failed, "$.data.items[0].id"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.data.rule").value("EMAIL_R5"));
    }

    private static String quote(String value) {
        return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }
}
