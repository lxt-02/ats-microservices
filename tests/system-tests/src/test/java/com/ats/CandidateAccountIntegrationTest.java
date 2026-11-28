package com.ats;

import com.ats.notification.application.port.out.OutgoingEmail;
import com.ats.support.IntegrationTestSupport;
import com.ats.support.RecordingEmailGateway;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Candidate accounts over HTTP: register (UC-01.7), email verification, login with lockout (UC-01.9,
 * NFR-SEC-03), forgot / reset password (UC-01.10), LinkedIn start (UC-01.8) and the "my applications" portal.
 */
@SpringBootTest
@AutoConfigureMockMvc
class CandidateAccountIntegrationTest extends IntegrationTestSupport {

    private static final Pattern TOKEN = Pattern.compile("token=([A-Za-z0-9_-]+)");
    private static final String PASSWORD = "Secret#2026";

    @Autowired
    private RecordingEmailGateway mailbox;

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private String linkToken(String email, String subjectStart) {
        OutgoingEmail mail = mailbox.await(m -> m.to().equals(email) && m.subject().startsWith(subjectStart));
        Matcher matcher = TOKEN.matcher(mail.html());
        assertTrue(matcher.find(), mail.html());
        return matcher.group(1);
    }

    private String register(String name, String email) throws Exception {
        return ok(json(post("/api/v1/auth/register"), """
                {"fullName": "%s", "email": "%s", "password": "%s"}""".formatted(name, email, PASSWORD)));
    }

    private MockHttpServletRequestBuilder login(String email, String password) {
        return json(post("/api/v1/auth/login"), """
                {"email": "%s", "password": "%s"}""".formatted(email, password));
    }

    @Test
    void candidateAccounts() throws Exception {
        String admin = token(994, "ADMIN");
        long recruiterId = user(admin, "Portal Recruiter", "RECRUITER");
        long managerId = user(admin, "Portal Manager", "HIRING_MANAGER");
        String recruiter = token(recruiterId, "RECRUITER");
        long jobId = publishedJob(recruiter, "Portal Job", department(admin, "Portal Dept"), managerId,
                javaSkill(recruiter));
        String email = "lan-" + run + "@example.com";

        // UC-01.7: password rules, account created and signed in, verification email
        mvc.perform(json(post("/api/v1/auth/register"), """
                        {"fullName": "Lan", "email": "%s", "password": "password"}""".formatted(email)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.data.rule").value("AUTH_R1"));
        String registered = register("Nguyen Thi Lan", email);
        assertEquals("CANDIDATE", JsonPath.read(registered, "$.data.user.role"));
        assertEquals(false, JsonPath.read(registered, "$.data.user.emailVerified"));
        String access = JsonPath.read(registered, "$.data.tokens.accessToken");
        mvc.perform(json(post("/api/v1/auth/register"), """
                        {"fullName": "Other", "email": "%s", "password": "%s"}""".formatted(email.toUpperCase(), PASSWORD)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Email already registered"));
        String verifyToken = linkToken(email, "Verify your email");

        // Portal: only after verification; a candidate sees the applications sent with this email
        apply(jobId, email);
        mvc.perform(get("/api/v1/me/applications").header(HttpHeaders.AUTHORIZATION, "Bearer " + access))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.data.rule").value("APPLICATION_R9"));
        mvc.perform(json(post("/api/v1/auth/email/verify"), "{\"token\": \"" + verifyToken + "\"}"))
                .andExpect(jsonPath("$.data.emailVerified").value(true));
        mvc.perform(json(post("/api/v1/auth/email/verify"), "{\"token\": \"" + verifyToken + "\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.data.rule").value("AUTH_R2"));
        mvc.perform(get("/api/v1/me/applications").header(HttpHeaders.AUTHORIZATION, "Bearer " + access))
                .andExpect(jsonPath("$.data[0].jobTitle").value("Portal Job " + run))
                .andExpect(jsonPath("$.data[0].status").value("UNDER_REVIEW"))
                .andExpect(jsonPath("$.data[0].applicationCode", startsWith("APP-")));
        mvc.perform(as(recruiter, get("/api/v1/me/applications"))).andExpect(status().isForbidden());

        // UC-01.9 with NFR-SEC-03 lockout after 5 failures
        mvc.perform(login(email, PASSWORD)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.tokens.refreshToken").exists());
        mvc.perform(login("nobody-" + run + "@example.com", PASSWORD)).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid email or password"));
        for (int i = 0; i < 4; i++) {
            mvc.perform(login(email, "Wrong#2026")).andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.message").value("Invalid email or password"));
        }
        mvc.perform(login(email, "Wrong#2026")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message", containsString("Too many failed attempts")));
        mvc.perform(login(email, PASSWORD)).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message", containsString("Try again in 15 minutes")));

        // UC-01.10: same answer for unknown emails; reset unlocks, signs out other sessions, verifies nothing new
        String refreshBefore = JsonPath.read(registered, "$.data.tokens.refreshToken");
        mvc.perform(json(post("/api/v1/auth/password/forgot"), "{\"email\": \"ghost-" + run + "@example.com\"}"))
                .andExpect(status().isAccepted());
        mvc.perform(json(post("/api/v1/auth/password/forgot"), "{\"email\": \"" + email + "\"}"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.message", containsString("If an account exists")));
        String resetToken = linkToken(email, "Reset your");
        mvc.perform(json(post("/api/v1/auth/password/reset"), """
                        {"token": "%s", "newPassword": "short"}""".formatted(resetToken)))
                .andExpect(jsonPath("$.data.rule").value("AUTH_R1"));
        mvc.perform(json(post("/api/v1/auth/password/reset"), """
                        {"token": "%s", "newPassword": "NewSecret#2027"}""".formatted(resetToken)))
                .andExpect(status().isOk());
        mvc.perform(json(post("/api/v1/auth/password/reset"), """
                        {"token": "%s", "newPassword": "Again#2028"}""".formatted(resetToken)))
                .andExpect(status().isConflict());
        mvc.perform(json(post("/api/v1/auth/refresh"), "{\"refreshToken\": \"" + refreshBefore + "\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(login(email, PASSWORD)).andExpect(status().isUnauthorized());
        mvc.perform(login(email, "NewSecret#2027")).andExpect(status().isOk());

        // The stored copy of a link email has no usable link (BRULE-07 log without secrets)
        String logs = ok(as(admin, get("/api/v1/email-logs")).param("type", "PASSWORD_RESET")
                .param("recipient", email));
        long logId = id(logs, "$.data.items[0].id");
        mvc.perform(as(admin, get("/api/v1/email-logs/{id}", logId)))
                .andExpect(jsonPath("$.data.body", containsString("[link removed]")));

        // Staff accounts do not sign in with a password (NFR-SEC-01)
        mvc.perform(login("portal.recruiter-" + run + "@ats.dev", PASSWORD)).andExpect(status().isUnauthorized());

        // UC-01.8: LinkedIn consent redirect with state cookie; a callback without that cookie is refused
        mvc.perform(get("/api/v1/auth/linkedin/authorize"))
                .andExpect(status().isFound())
                .andExpect(header().string(HttpHeaders.LOCATION, startsWith("https://www.linkedin.com/oauth/v2/authorization")))
                .andExpect(header().string(HttpHeaders.LOCATION, containsString("scope=openid%20profile%20email")))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("ATS_LINKEDIN_OAUTH=")));
        mvc.perform(get("/api/v1/auth/linkedin/callback").param("code", "c").param("state", "s"))
                .andExpect(status().isUnauthorized());
    }
}
