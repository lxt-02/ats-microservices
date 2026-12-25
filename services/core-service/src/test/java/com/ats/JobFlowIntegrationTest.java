package com.ats;

import com.ats.support.CoreApiTest;
import org.junit.jupiter.api.Test;

import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Job flow over real HTTP: create, approve, publish, Career Site. */
class JobFlowIntegrationTest extends CoreApiTest {

    @Test
    void createSubmitApprovePublishAndShowOnCareerSite() throws Exception {
        String recruiter = token(RECRUITER, "RECRUITER");
        String manager = token(MANAGER, "HIRING_MANAGER");

        HttpResponse<String> created = send("POST", "/api/v1/jobs", recruiter, """
                {"title":"Java Developer","departmentId":1,"employmentType":"FULL_TIME","location":"Ha Noi",
                 "positionsCount":2,"salaryMin":1000,"salaryMax":2000,"salaryCurrency":"USD",
                 "description":"<p>Build the ATS</p>","hiringManagerId":%d,"deadline":"%s",
                 "priority":"NORMAL","requiresApproval":true}
                """.formatted(MANAGER, LocalDate.now().plusDays(30)));
        assertEquals(201, created.statusCode(), created.body());
        Matcher id = Pattern.compile("\"data\":\\{\"id\":(\\d+)").matcher(created.body());
        assertTrue(id.find(), created.body());
        String job = "/api/v1/jobs/" + id.group(1);

        // Skills are required to submit
        HttpResponse<String> skill = send("POST", "/api/v1/skills", token(1, "ADMIN"),
                "{\"name\":\"Flow Test Skill\",\"category\":\"Backend\"}");
        assertEquals(201, skill.statusCode(), skill.body());
        Matcher skillId = Pattern.compile("\"id\":(\\d+)").matcher(skill.body());
        assertTrue(skillId.find(), skill.body());
        HttpResponse<String> updated = send("PUT", job, recruiter, """
                {"title":"Java Developer","departmentId":1,"employmentType":"FULL_TIME","location":"Ha Noi",
                 "positionsCount":2,"salaryMin":1000,"salaryMax":2000,"salaryCurrency":"USD",
                 "description":"<p>Build the ATS</p>","skillIds":[%s],"hiringManagerId":%d,"deadline":"%s",
                 "priority":"NORMAL","requiresApproval":true}
                """.formatted(skillId.group(1), MANAGER, LocalDate.now().plusDays(30)));
        assertEquals(200, updated.statusCode(), updated.body());

        expect(send("POST", job + "/submit", recruiter, null), "PENDING_APPROVAL");
        expect(send("POST", job + "/approve", manager, null), "DRAFT");
        expect(send("POST", job + "/publish", recruiter, null), "PUBLISHED");

        HttpResponse<String> careerSite = send("GET", "/api/v1/public/jobs", null, null);
        assertEquals(200, careerSite.statusCode(), careerSite.body());
        assertTrue(careerSite.body().contains("Java Developer"), careerSite.body());
        assertTrue(careerSite.body().contains("Engineering"), careerSite.body());
    }

    @Test
    void rejectsMissingForgedAndWrongRoleTokens() throws Exception {
        assertEquals(401, send("GET", "/api/v1/jobs", null, null).statusCode());
        assertEquals(401, send("GET", "/api/v1/jobs", token(RECRUITER, "RECRUITER") + "x", null).statusCode());
        assertEquals(403, send("GET", "/api/v1/jobs", token(99, "CANDIDATE"), null).statusCode());
    }

    @Test
    void rejectsAnUnknownHiringManager() throws Exception {
        HttpResponse<String> response = send("POST", "/api/v1/jobs", token(RECRUITER, "RECRUITER"),
                "{\"title\":\"QA\",\"hiringManagerId\":404}");
        assertEquals(400, response.statusCode(), response.body());
    }
}
