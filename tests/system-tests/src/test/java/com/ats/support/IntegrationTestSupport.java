package com.ats.support;

import com.ats.auth.application.port.out.AccessTokenIssuer;
import com.jayway.jsonpath.JsonPath;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.RequestBuilder;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.io.InputStream;
import java.util.List;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Helpers shared by HTTP integration tests: users, jobs, applications and pipeline moves. */
public abstract class IntegrationTestSupport {

    protected static final String DOCX = "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
    protected static final String XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected AccessTokenIssuer tokens;

    protected final String run = UUID.randomUUID().toString().substring(0, 8);

    protected String token(long userId, String role) {
        return tokens.issue(userId, List.of(role)).token();
    }

    protected static MockHttpServletRequestBuilder as(String token, MockHttpServletRequestBuilder request) {
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token).contentType(MediaType.APPLICATION_JSON);
    }

    protected static long id(String json, String path) {
        return ((Number) JsonPath.read(json, path)).longValue();
    }

    protected String ok(RequestBuilder request) throws Exception {
        return mvc.perform(request).andExpect(status().is2xxSuccessful()).andReturn().getResponse()
                .getContentAsString();
    }

    protected long user(String admin, String name, String role) throws Exception {
        return id(ok(as(admin, post("/api/v1/users/local")).content("""
                {"fullName": "%s", "email": "%s-%s@ats.dev", "role": "%s"}
                """.formatted(name, name.toLowerCase().replace(' ', '.'), run, role))), "$.data.id");
    }

    protected long department(String admin, String name) throws Exception {
        return id(ok(as(admin, post("/api/v1/departments")).content("{\"name\": \"" + name + " " + run + "\"}")),
                "$.data.id");
    }

    protected long javaSkill(String token) throws Exception {
        List<Number> skills = JsonPath.read(ok(as(token, get("/api/v1/skills")).param("keyword", "Java")),
                "$.data[*].id");
        return skills.get(0).longValue();
    }

    protected long publishedJob(String recruiter, String title, long departmentId, long managerId, long skillId)
            throws Exception {
        long jobId = id(ok(as(recruiter, post("/api/v1/jobs")).content("""
                {"title": "%s %s", "departmentId": %d, "description": "<p>Work</p>", "skillIds": [%d],
                 "hiringManagerId": %d, "requiresApproval": false}
                """.formatted(title, run, departmentId, skillId, managerId))), "$.data.id");
        ok(as(recruiter, post("/api/v1/jobs/{id}/publish", jobId)));
        return jobId;
    }

    protected long apply(long jobId, String email) throws Exception {
        return apply(jobId, email, null);
    }

    /** Career Site application; {@code utmSource} is optional. */
    protected long apply(long jobId, String email, String utmSource) throws Exception {
        byte[] cv;
        try (InputStream in = IntegrationTestSupport.class.getResourceAsStream("/cv/sample-cv.docx")) {
            cv = in.readAllBytes();
        }
        var request = multipart("/api/v1/public/jobs/{id}/applications", jobId)
                .file(new MockMultipartFile("cv", "cv.docx", DOCX, cv))
                .param("fullName", "Candidate " + email).param("email", email);
        if (utmSource != null) {
            request.param("utmSource", utmSource);
        }
        return id(ok(request), "$.data.applicationId");
    }

    protected void moveTo(String recruiter, long applicationId, String... stages) throws Exception {
        for (String stage : stages) {
            ok(as(recruiter, post("/api/v1/applications/{id}/move", applicationId))
                    .content("{\"toStatus\": \"" + stage + "\"}"));
        }
    }
}
