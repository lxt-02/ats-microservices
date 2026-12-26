package com.ats;

import com.ats.support.CoreApiTest;
import com.ats.shared.infrastructure.time.ClockConfiguration;
import com.jayway.jsonpath.JsonPath;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;

import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** UC-03.5, UC-03.6 and non-UI function 18: reports, files for the HR director and the cost per hire. */
class ReportIntegrationTest extends CoreApiTest {

    private static final String COSTS = "/api/v1/recruitment-costs";

    @Test
    void theReportShowsTheCostPerHireAndIsExportedAsPdf() throws Exception {
        String job = publishedJob(2);
        String hired = offered(job, email());
        sentOffer(hired);
        assertEquals(200, send("POST", hired + "/offer-outcome", recruiter(), "{\"accepted\":true}").statusCode());
        apply(job, email(), Map.of("utmSource", "tuyển_dụng_việt"));

        assertEquals(403, cost("1000", null, null, recruiter()).statusCode(), "not a cost of an own job");
        assertEquals(400, cost("-1", null, id(job), recruiter()).statusCode());
        assertEquals(201, cost("3000000", "tuyển_dụng_việt", id(job), recruiter()).statusCode());
        HttpResponse<String> general = cost("500000", null, id(job), token(1, "ADMIN"));
        assertEquals(201, general.statusCode());

        LocalDate today = LocalDate.now(ClockConfiguration.BUSINESS_ZONE);
        assertEquals(400, cost(today.plusDays(1), "1", null, id(job), recruiter()).statusCode());
        HttpResponse<String> unused = cost(today, "700000", "TopCV", id(job), recruiter());
        assertEquals(201, unused.statusCode());
        assertEquals(List.of(0), JsonPath.read(send("GET", "/api/v1/reports/sources?jobId=" + id(job), recruiter(),
                null).body(), "$.data.rows[?(@.cost == 700000.0)].applications"));
        assertEquals(204, send("DELETE", COSTS + "/" + JsonPath.read(unused.body(), "$.data.id"), recruiter(), null)
                .statusCode());

        String report = send("GET", "/api/v1/reports/pipeline?jobId=" + id(job), recruiter(), null).body();
        assertEquals(3500000.0, ((Number) JsonPath.read(report, "$.data.costPerHire")).doubleValue());
        String sources = send("GET", "/api/v1/reports/sources?jobId=" + id(job), recruiter(), null).body();
        assertEquals(List.of(3000000.0), JsonPath.read(sources,
                "$.data.rows[?(@.source == 'Tuyển Dụng Việt')].cost"));

        byte[] file = download("/api/v1/reports/export?format=PDF&jobId=" + id(job), recruiter());
        Files.write(Path.of("target/report.pdf"), file);
        String pdf;
        try (PDDocument document = Loader.loadPDF(file)) {
            pdf = new PDFTextStripper().getText(document);
        }
        assertTrue(pdf.contains("Pipeline chart") && pdf.contains("Tuyển Dụng Việt") && pdf.contains("3,500,000"), pdf);

        String path = COSTS + "/" + JsonPath.read(general.body(), "$.data.id");
        assertEquals(204, send("DELETE", path, recruiter(), null).statusCode());
        assertEquals(404, send("DELETE", path, recruiter(), null).statusCode());
        assertEquals(1, ((List<?>) JsonPath.read(send("GET", COSTS, recruiter(), null).body(),
                "$.data[?(@.jobId == " + id(job) + ")]")).size());
    }

    private HttpResponse<String> cost(String amount, String source, Object job, String token) throws Exception {
        return cost(LocalDate.of(2026, 1, 15), amount, source, job, token);
    }

    private HttpResponse<String> cost(LocalDate date, String amount, String source, Object job, String token)
            throws Exception {
        return send("POST", COSTS, token, """
                {"date": "%s", "amount": %s, "source": %s, "jobId": %s}
                """.formatted(date, amount, source == null ? null : '"' + source + '"', job));
    }
}
