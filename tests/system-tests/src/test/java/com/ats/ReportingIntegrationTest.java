package com.ats;

import com.ats.support.IntegrationTestSupport;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Dashboard analytics over HTTP: funnel and conversions (UC-03.5), UTM sources (UC-03.6), export, scope. */
@SpringBootTest
@AutoConfigureMockMvc
class ReportingIntegrationTest extends IntegrationTestSupport {

    @Test
    void recruitmentReports() throws Exception {
        String admin = token(995, "ADMIN");
        long recruiterId = user(admin, "Report Recruiter", "RECRUITER");
        long otherId = user(admin, "Report Other", "RECRUITER");
        long managerId = user(admin, "Report Manager", "HIRING_MANAGER");
        String recruiter = token(recruiterId, "RECRUITER");
        String other = token(otherId, "RECRUITER");
        String manager = token(managerId, "HIRING_MANAGER");
        long teamId = department(admin, "Report Team");
        long jobId = publishedJob(recruiter, "Report Job", department(admin, "Report Dept"), managerId,
                javaSkill(recruiter));

        long hired = apply(jobId, "rep-hired-" + run + "@example.com", "linkedin");
        long rejected = apply(jobId, "rep-rejected-" + run + "@example.com", "LinkedIn");
        long passed = apply(jobId, "rep-passed-" + run + "@example.com", "topcv");
        apply(jobId, "rep-new-" + run + "@example.com", null);
        moveTo(recruiter, hired, "CV_SCREENING", "CV_PASSED", "TECHNICAL_INTERVIEW", "TECH_PASSED", "HM_INTERVIEW");
        ok(as(manager, post("/api/v1/applications/{id}/hm-decision", hired))
                .content("{\"decision\": \"APPROVE\", \"teamId\": " + teamId + "}"));
        ok(as(recruiter, post("/api/v1/applications/{id}/offer-outcome", hired)).content("{\"accepted\": true}"));
        moveTo(recruiter, rejected, "CV_SCREENING", "REJECTED");
        moveTo(recruiter, passed, "CV_SCREENING", "CV_PASSED");

        String today = LocalDate.now().toString();
        mvc.perform(as(recruiter, get("/api/v1/reports/pipeline")).param("jobId", String.valueOf(jobId))
                        .param("from", LocalDate.now().minusDays(1).toString()).param("to", today))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalApplications").value(4))
                .andExpect(jsonPath("$.data.funnel[0].count").value(4))
                .andExpect(jsonPath("$.data.funnel[2].stage").value("CV_PASSED"))
                .andExpect(jsonPath("$.data.funnel[2].count").value(2))
                .andExpect(jsonPath("$.data.funnel[7].count").value(1))
                .andExpect(jsonPath("$.data.conversions[0].key").value("APPLICATION_TO_CV_PASS"))
                .andExpect(jsonPath("$.data.conversions[0].rate").value(50.0))
                .andExpect(jsonPath("$.data.conversions[6].rate").value(25.0))
                .andExpect(jsonPath("$.data.outcomes.HIRED").value(1))
                .andExpect(jsonPath("$.data.outcomes.REJECTED").value(1))
                .andExpect(jsonPath("$.data.outcomes.IN_PROGRESS").value(2))
                .andExpect(jsonPath("$.data.averageDaysToHire").value(0.0))
                .andExpect(jsonPath("$.data.teamAssignments[0].name").value("Report Team " + run));
        mvc.perform(as(recruiter, get("/api/v1/reports/pipeline")).param("jobId", String.valueOf(jobId))
                        .param("from", LocalDate.now().plusDays(1).toString()))
                .andExpect(jsonPath("$.data.totalApplications").value(0));

        // UC-03.6: by UTM source (case-insensitive), the hiring manager sees the job too
        mvc.perform(as(manager, get("/api/v1/reports/sources")).param("jobId", String.valueOf(jobId)))
                .andExpect(jsonPath("$.data.rows[0].source").value("Linkedin"))
                .andExpect(jsonPath("$.data.rows[0].applications").value(2))
                .andExpect(jsonPath("$.data.rows[0].hired").value(1))
                .andExpect(jsonPath("$.data.rows[0].hireRate").value(50.0));

        // Scope (BRULE-01): another recruiter has no data and cannot ask for this job
        mvc.perform(as(other, get("/api/v1/reports/pipeline")).param("jobId", String.valueOf(jobId)))
                .andExpect(status().isForbidden());
        mvc.perform(as(other, get("/api/v1/reports/pipeline")))
                .andExpect(jsonPath("$.data.totalApplications").value(0));
        mvc.perform(as(token(1, "CANDIDATE"), get("/api/v1/reports/pipeline"))).andExpect(status().isForbidden());
        mvc.perform(as(recruiter, get("/api/v1/reports/pipeline")).param("from", today)
                        .param("to", LocalDate.now().minusDays(3).toString()))
                .andExpect(status().isBadRequest());

        // Export for the HR Director
        byte[] xlsx = mvc.perform(as(recruiter, get("/api/v1/reports/export")).param("jobId", String.valueOf(jobId)))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("recruitment-report-")))
                .andReturn().getResponse().getContentAsByteArray();
        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(xlsx))) {
            assertEquals("Summary", workbook.getSheetAt(0).getSheetName());
            assertEquals("Funnel", workbook.getSheetAt(1).getSheetName());
            assertEquals(4.0, workbook.getSheet("Funnel").getRow(1).getCell(1).getNumericCellValue());
            assertEquals("Linkedin", workbook.getSheet("Sources").getRow(1).getCell(0).getStringCellValue());
        }
        String csv = new String(mvc.perform(as(recruiter, get("/api/v1/reports/export"))
                        .param("jobId", String.valueOf(jobId)).param("format", "CSV"))
                .andExpect(header().string("Content-Type", containsString("text/csv")))
                .andReturn().getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
        assertTrue(csv.contains("Conversion rates") && csv.contains("Application → CV Pass,4,2,50.0"), csv);
    }
}
