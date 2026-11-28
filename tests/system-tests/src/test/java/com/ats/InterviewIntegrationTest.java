package com.ats;

import com.ats.support.IntegrationTestSupport;
import com.ats.support.Workbooks;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasItems;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Interview management over HTTP: Interview Notes templates (UC-04.6), Technical Interview scheduling (UC-02.11),
 * notes import (UC-02.12, BRULE-03), interviewed candidates list (UC-02.13), HM interview (UC-02.15) and the
 * links with the pipeline.
 */
@SpringBootTest
@AutoConfigureMockMvc
class InterviewIntegrationTest extends IntegrationTestSupport {

    private static String at(int daysFromNow, int hour) {
        return OffsetDateTime.now(ZoneOffset.ofHours(7)).plusDays(daysFromNow).withHour(hour).withMinute(0)
                .withSecond(0).withNano(0).toString();
    }

    private static MockMultipartHttpServletRequestBuilder upload(String token, String url, Object id, String name,
                                                                 byte[] content) {
        MockMultipartHttpServletRequestBuilder request = id == null ? multipart(url) : multipart(url, id);
        request.file(new MockMultipartFile("file", name, XLSX, content));
        request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        return request;
    }

    private static Map<String, Object> notes(String applicationCode, Object score, String result) {
        Map<String, Object> rows = new LinkedHashMap<>();
        rows.put("Application ID:", applicationCode);
        rows.put("Interviewer Name:", "Tran Van B");
        rows.put("Interview Date:", LocalDate.now().plusDays(2));
        rows.put("Result (Pass/Fail):", result);
        rows.put("Evaluation Score (1-10):", score);
        rows.put("Comments:", "Strong Spring Boot, good SQL");
        return rows;
    }

    @Test
    void interviewRounds() throws Exception {
        String admin = token(992, "ADMIN");
        long recruiterId = user(admin, "Interview Recruiter", "RECRUITER");
        long otherId = user(admin, "Interview Other", "RECRUITER");
        long managerId = user(admin, "Interview Manager", "HIRING_MANAGER");
        String recruiter = token(recruiterId, "RECRUITER");
        String other = token(otherId, "RECRUITER");
        String manager = token(managerId, "HIRING_MANAGER");
        long departmentId = department(admin, "Interview Dept");
        long teamId = department(admin, "Interview Team");
        long jobId = publishedJob(recruiter, "Interview Job", departmentId, managerId, javaSkill(recruiter));
        long first = apply(jobId, "int-first-" + run + "@example.com");
        long second = apply(jobId, "int-second-" + run + "@example.com");

        // UC-04.6: only admins upload; the template must contain every required field
        mvc.perform(upload(recruiter, "/api/v1/interview-templates", null, "t.xlsx", Workbooks.emptyTemplate()))
                .andExpect(status().isForbidden());
        Map<String, Object> incomplete = new LinkedHashMap<>();
        incomplete.put("Interviewer Name:", null);
        incomplete.put("Comments:", null);
        mvc.perform(upload(admin, "/api/v1/interview-templates", null, "bad.xlsx", Workbooks.keyValue(incomplete)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.data.rule").value("INTERVIEW_R8"))
                .andExpect(jsonPath("$.data.missingFields", hasItems("Interview Date", "Result", "Evaluation Score")));
        mvc.perform(upload(admin, "/api/v1/interview-templates", null, "cv.pdf", "%PDF".getBytes()))
                .andExpect(jsonPath("$.data.rule").value("INTERVIEW_R7"));
        long templateId = id(ok(upload(admin, "/api/v1/interview-templates", null, "Interview Notes.xlsx",
                Workbooks.emptyTemplate()).param("name", "Standard " + run)), "$.data.id");
        mvc.perform(as(recruiter, get("/api/v1/interview-templates")).param("active", "true"))
                .andExpect(jsonPath("$.data[*].id", hasItem((int) templateId)));
        mvc.perform(as(recruiter, get("/api/v1/interview-templates/{id}/file", templateId)))
                .andExpect(status().isOk());

        String technical = """
                {"round": "TECHNICAL", "candidates": [{"applicationId": %d, "scheduledAt": "%s"}],
                 "durationMinutes": 60, "location": "https://meet.google.com/abc-defg-hij",
                 "interviewerName": "Tran Van B", "interviewerEmail": "b.tran@partner.dev", "templateId": %d}
                """;

        // UC-02.11: only after CV screening passed
        mvc.perform(as(recruiter, post("/api/v1/interviews")).content(technical.formatted(first, at(3, 9), templateId)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.data.rule").value("INTERVIEW_R1"));
        moveTo(recruiter, first, "CV_SCREENING", "CV_PASSED");
        moveTo(recruiter, second, "CV_SCREENING", "CV_PASSED");
        mvc.perform(as(other, post("/api/v1/interviews")).content(technical.formatted(first, at(3, 9), templateId)))
                .andExpect(status().isForbidden());
        mvc.perform(as(recruiter, post("/api/v1/interviews")).content(technical.formatted(first, at(-1, 9), templateId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.data.rule").value("INTERVIEW_R2"));

        // Batch: both candidates, the cards move to Technical Interview
        String batch = ok(as(recruiter, post("/api/v1/interviews")).content("""
                {"round": "TECHNICAL", "candidates": [{"applicationId": %d, "scheduledAt": "%s"},
                                                      {"applicationId": %d, "scheduledAt": "%s"}],
                 "durationMinutes": 60, "location": "https://meet.google.com/abc-defg-hij",
                 "interviewerName": "Tran Van B", "interviewerEmail": "b.tran@partner.dev"}
                """.formatted(first, at(3, 9), second, at(3, 10))));
        long interviewId = id(batch, "$.data[0].id");
        long secondInterviewId = id(batch, "$.data[1].id");
        mvc.perform(as(recruiter, get("/api/v1/applications/{id}", first)))
                .andExpect(jsonPath("$.data.status").value("TECHNICAL_INTERVIEW"));
        mvc.perform(as(recruiter, get("/api/v1/interviews/{id}", interviewId)))
                .andExpect(jsonPath("$.data.status").value("SCHEDULED"))
                .andExpect(jsonPath("$.data.templateId").value(templateId))
                .andExpect(jsonPath("$.data.candidateName").value("Candidate int-first-" + run + "@example.com"));
        mvc.perform(as(recruiter, post("/api/v1/interviews")).content(technical.formatted(first, at(4, 9), templateId)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.data.rule").value("INTERVIEW_R4"));
        mvc.perform(as(recruiter, put("/api/v1/interviews/{id}", interviewId)).content("""
                {"scheduledAt": "%s", "durationMinutes": 90, "location": "Room 5"}
                """.formatted(at(4, 14))))
                .andExpect(jsonPath("$.data.durationMinutes").value(90))
                .andExpect(jsonPath("$.data.location").value("Room 5"));

        // UC-02.12: the file must match the template (BRULE-03), every problem is listed
        String code = com.jayway.jsonpath.JsonPath.read(ok(as(recruiter, get("/api/v1/interviews/{id}", interviewId))),
                "$.data.applicationCode");
        mvc.perform(upload(recruiter, "/api/v1/interviews/{id}/notes", interviewId, "notes.xlsx",
                        Workbooks.keyValue(notes(code, 11, "Maybe"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.data.rule").value("INTERVIEW_R5"))
                .andExpect(jsonPath("$.data.errors[*].field", hasItems("Result", "Evaluation Score")));
        mvc.perform(upload(recruiter, "/api/v1/interviews/{id}/notes", interviewId, "notes.xlsx",
                        Workbooks.keyValue(notes("APP-1999-99999", 8, "Pass"))))
                .andExpect(jsonPath("$.data.errors[0].field").value("Application ID"));
        mvc.perform(upload(other, "/api/v1/interviews/{id}/notes", interviewId, "notes.xlsx",
                        Workbooks.keyValue(notes(code, 8, "Pass"))))
                .andExpect(status().isForbidden());
        mvc.perform(upload(recruiter, "/api/v1/interviews/{id}/notes", interviewId, "notes-b.xlsx",
                        Workbooks.keyValue(notes(code, 8.5, "Pass"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("COMPLETED"))
                .andExpect(jsonPath("$.data.notes.result").value("PASS"))
                .andExpect(jsonPath("$.data.notes.score").value(8.5))
                .andExpect(jsonPath("$.data.notes.fileName").value("notes-b.xlsx"));
        mvc.perform(as(manager, get("/api/v1/interviews/{id}/notes/file", interviewId))).andExpect(status().isOk());

        // UC-02.13: interviewed candidates, filtered by result; scope per job (BRULE-01)
        mvc.perform(as(recruiter, get("/api/v1/interviews")).param("jobId", String.valueOf(jobId))
                        .param("round", "TECHNICAL").param("result", "PASS").param("sort", "score,desc"))
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.items[0].id").value(interviewId))
                .andExpect(jsonPath("$.data.items[0].notes.comments").value("Strong Spring Boot, good SQL"))
                .andExpect(jsonPath("$.data.items[0].jobTitle").value("Interview Job " + run));
        mvc.perform(as(other, get("/api/v1/interviews")).param("jobId", String.valueOf(jobId)))
                .andExpect(status().isForbidden());
        mvc.perform(as(other, get("/api/v1/interviews")).param("applicationId", String.valueOf(first)))
                .andExpect(jsonPath("$.data.totalElements").value(0));

        // Rejecting the second candidate cancels the open interview
        moveTo(recruiter, second, "REJECTED");
        mvc.perform(as(recruiter, get("/api/v1/interviews/{id}", secondInterviewId)))
                .andExpect(jsonPath("$.data.status").value("CANCELLED"))
                .andExpect(jsonPath("$.data.cancelReason").value("Application rejected"));

        // UC-02.15: after Technical Passed, with the job's hiring manager by default
        String hmRound = """
                {"round": "HIRING_MANAGER", "candidates": [{"applicationId": %d, "scheduledAt": "%s"}],
                 "durationMinutes": 45, "location": "Meeting room 3"}
                """.formatted(first, at(6, 15));
        mvc.perform(as(recruiter, post("/api/v1/interviews")).content(hmRound))
                .andExpect(jsonPath("$.data.rule").value("INTERVIEW_R1"));
        moveTo(recruiter, first, "TECH_PASSED");
        long hmInterviewId = id(ok(as(recruiter, post("/api/v1/interviews")).content(hmRound)), "$.data[0].id");
        mvc.perform(as(manager, get("/api/v1/interviews/{id}", hmInterviewId)))
                .andExpect(jsonPath("$.data.interviewer.userId").value(managerId))
                .andExpect(jsonPath("$.data.templateId").doesNotExist());
        mvc.perform(as(recruiter, get("/api/v1/applications/{id}", first)))
                .andExpect(jsonPath("$.data.status").value("HM_INTERVIEW"));
        mvc.perform(upload(recruiter, "/api/v1/interviews/{id}/notes", hmInterviewId, "n.xlsx",
                        Workbooks.keyValue(notes(code, 8, "Pass"))))
                .andExpect(jsonPath("$.data.rule").value("INTERVIEW_R6"));

        // The HM's decision completes the HM interview; history shows both rounds (UC-03.2)
        ok(as(manager, post("/api/v1/applications/{id}/hm-decision", first))
                .content("{\"decision\": \"APPROVE\", \"teamId\": " + teamId + ", \"comment\": \"Great fit\"}"));
        mvc.perform(as(manager, get("/api/v1/interviews")).param("applicationId", String.valueOf(first))
                        .param("sort", "scheduledAt,asc"))
                .andExpect(jsonPath("$.data.items[*].round", hasItems("TECHNICAL", "HIRING_MANAGER")))
                .andExpect(jsonPath("$.data.items[1].status").value("COMPLETED"))
                .andExpect(jsonPath("$.data.items[1].notes.result").value("PASS"));

        // Deactivated templates are not used by default
        mvc.perform(as(admin, put("/api/v1/interview-templates/{id}", templateId))
                        .content("{\"name\": \"Old " + run + "\", \"active\": false}"))
                .andExpect(jsonPath("$.data.active").value(false));
    }
}
