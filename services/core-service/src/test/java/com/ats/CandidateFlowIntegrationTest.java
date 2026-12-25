package com.ats;

import com.ats.candidate.application.contract.ApplicationDirectory;
import com.ats.candidate.infrastructure.job.ResumeCvParsingScheduler;
import com.ats.support.CoreApiTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.net.http.HttpResponse;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Candidate module over real HTTP: import and parsing, data isolation, transfer, HM decision, reopen, notes. */
class CandidateFlowIntegrationTest extends CoreApiTest {

    private static final long OTHER_RECRUITER = 13;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private ResumeCvParsingScheduler resumeParsing;

    @Autowired
    private ApplicationDirectory applications;

    @Test
    void importsTheGoodFilesReportsTheBadOnesAndParses() throws Exception {
        String job = publishedJob(1);
        HttpResponse<String> response = upload("/api/v1/candidates/import", recruiter(), Map.of("jobId", id(job)),
                "files", List.of("sample-cv.pdf", "notes.txt", "sample-cv.docx"));
        assertEquals(200, response.statusCode(), response.body());
        assertEquals(2, number(response, "imported"));
        assertEquals(1, number(response, "failed"));

        int candidate = number(response, "candidateId");
        awaitParsed(number(response, "cvId"));
        String profile = profile(candidate, recruiter()).body();
        assertTrue(profile.contains("ngoc.tran@example.com"), profile);
        assertTrue(profile.contains("\"jobId\":" + id(job)), profile);
    }

    @Test
    void anImportedDuplicateCanBeCompletedAndCorrected() throws Exception {
        int first = importPdf();
        int second = importPdf();
        assertTrue(profile(second, recruiter()).body().contains("\"duplicate\":true"));

        // Same email as the older profile: the recruiter can still fix the name
        HttpResponse<String> kept = send("PUT", "/api/v1/candidates/" + second, recruiter(),
                "{\"fullName\":\"Ngoc Tran\",\"email\":\"ngoc.tran@example.com\",\"skillIds\":[1]}");
        assertEquals(200, kept.statusCode(), kept.body());
        assertTrue(kept.body().contains("\"duplicate\":true"), kept.body());

        // Another person after all
        HttpResponse<String> corrected = send("PUT", "/api/v1/candidates/" + second, recruiter(),
                "{\"fullName\":\"Ngoc Tran\",\"email\":\"" + email() + "\",\"skillIds\":[1]}");
        assertTrue(corrected.body().contains("\"duplicate\":false"), corrected.body());

        // Taking over somebody else's email is still refused
        assertEquals(409, send("PUT", "/api/v1/candidates/" + second, recruiter(),
                "{\"fullName\":\"Ngoc Tran\",\"email\":\"ngoc.tran@example.com\"}").statusCode());
        assertTrue(first < second);
    }

    @Test
    void aRecruiterSeesOnlyTheApplicationsAndCvsOfTheirJobs() throws Exception {
        String other = token(OTHER_RECRUITER, "RECRUITER");
        String mine = publishedJob(1);
        String theirs = publishedJob(1, other);
        String email = email();
        String myApplication = apply(mine, email);
        HttpResponse<String> theirDetail = send("GET", apply(theirs, email), other, null);
        int candidate = number(theirDetail, "candidateId");
        int theirCv = number(theirDetail, "cvId");
        int myCv = number(send("GET", myApplication, recruiter(), null), "cvId");

        String profile = profile(candidate, recruiter()).body();
        assertTrue(profile.contains("\"jobId\":" + id(mine)), profile);
        assertFalse(profile.contains("\"jobId\":" + id(theirs)), profile);
        assertEquals(200, download(candidate, myCv, recruiter()));
        assertEquals(404, download(candidate, theirCv, recruiter()));
        assertEquals(200, download(candidate, theirCv, other));
        // An admin sees everything
        String all = profile(candidate, token(1, "ADMIN")).body();
        assertTrue(all.contains("\"jobId\":" + id(mine)) && all.contains("\"jobId\":" + id(theirs)), all);

        HttpResponse<String> found = send("GET", "/api/v1/candidates?keyword=" + email, recruiter(), null);
        assertEquals(1, number(found, "applicationCount"));
        assertEquals(myCv, jdbc.queryForObject("SELECT cv_id FROM applications WHERE id = ?", Integer.class,
                Long.valueOf(id(myApplication))));
        assertTrue(found.body().matches("(?s).*\"latestCv\":\\{\"[a-zA-Z]+\":" + myCv + "[,}].*"), found.body());

        assertEquals(404, profile(candidate, token(99, "RECRUITER")).statusCode());
        assertEquals(403, send("GET", myApplication, other, null).statusCode());
    }

    @Test
    void transferKeepsWhereTheCandidateCameFrom() throws Exception {
        String source = publishedJob(1);
        String target = publishedJob(1);
        String application = apply(source, email());
        move(application, "CV_SCREENING");
        String transfer = "{\"targetJobId\":" + id(target) + ",\"note\":\"Better fit\"}";
        HttpResponse<String> moved = send("POST", application + "/transfer", recruiter(), transfer);
        assertEquals(200, moved.statusCode(), moved.body());

        expect(send("GET", application, recruiter(), null), "TRANSFERRED");
        String board = send("GET", "/api/v1/pipeline/board?jobId=" + id(target), recruiter(), null).body();
        String copy = "/api/v1/applications/" + jdbc.queryForObject(
                "SELECT id FROM applications WHERE transferred_from_id = ?", Long.class,
                Long.valueOf(id(application)));
        assertTrue(board.contains("\"applicationId\":" + id(copy)), board);
        HttpResponse<String> detail = send("GET", copy, recruiter(), null);
        expect(detail, "NEW");
        assertTrue(detail.body().contains("Transferred from job " + id(source) + " (Test Job) by user 11: Better fit"),
                detail.body());

        // BRULE-04: not after round 1
        move(copy, "CV_SCREENING", "CV_PASSED");
        HttpResponse<String> late = send("POST", copy + "/transfer", recruiter(),
                "{\"targetJobId\":" + id(publishedJob(1)) + "}");
        assertEquals(409, late.statusCode());
        assertTrue(late.body().contains("APPLICATION_R4"), late.body());
    }

    @Test
    void candidatesAreRejectedOnlyInARound() throws Exception {
        String application = apply(publishedJob(1), email());
        for (String next : List.of("CV_SCREENING", "CV_PASSED", "TECHNICAL_INTERVIEW")) {
            boolean between = !"CV_PASSED".equals(next);
            String before = send("GET", application, recruiter(), null).body();
            assertEquals(!between, before.contains("\"REJECTED\""), before);
            if (between) {
                HttpResponse<String> refused = send("POST", application + "/move", recruiter(),
                        "{\"toStatus\":\"REJECTED\"}");
                assertEquals(409, refused.statusCode(), refused.body());
                assertTrue(refused.body().contains("APPLICATION_R3"), refused.body());
            }
            move(application, next);
        }
        expect(send("POST", application + "/move", recruiter(), "{\"toStatus\":\"REJECTED\"}"), "REJECTED");
    }

    @Test
    void onlyTheHiringManagerRejectsAfterTheHmInterview() throws Exception {
        String application = apply(publishedJob(1), email());
        move(application, "CV_SCREENING", "CV_PASSED", "TECHNICAL_INTERVIEW", "TECH_PASSED", "HM_INTERVIEW");

        HttpResponse<String> refused = send("POST", application + "/move", recruiter(), "{\"toStatus\":\"REJECTED\"}");
        assertEquals(409, refused.statusCode(), refused.body());
        assertTrue(refused.body().contains("APPLICATION_R10"), refused.body());
        assertTrue(send("GET", application, recruiter(), null).body().contains("\"allowedMoves\":[]"));

        assertEquals(403, send("POST", application + "/hm-decision", token(98, "HIRING_MANAGER"),
                "{\"decision\":\"REJECT\",\"comment\":\"No\"}").statusCode());
        assertEquals(400, send("POST", application + "/hm-decision", manager(), "{\"decision\":\"REJECT\"}")
                .statusCode());
        expect(send("POST", application + "/hm-decision", manager(),
                "{\"decision\":\"REJECT\",\"comment\":\"Not a fit\"}"), "REJECTED");
        expect(send("POST", application + "/reopen", recruiter(), "{}"), "HM_INTERVIEW");
    }

    @Test
    void aReopenedOfferKeepsItsTeam() throws Exception {
        String job = publishedJob(1);
        String application = offered(job, email());
        expect(send("POST", application + "/offer-outcome", recruiter(), "{\"accepted\":false}"), "OFFER_DECLINED");
        expect(send("POST", application + "/reopen", recruiter(), "{\"note\":\"Changed their mind\"}"), "OFFERED");
        expect(send("POST", application + "/offer-outcome", recruiter(), "{\"accepted\":true}"), "HIRED");

        String assignments = send("GET", "/api/v1/applications/assignments?jobId=" + id(job), recruiter(), null)
                .body();
        assertTrue(assignments.contains("Engineering") && assignments.contains("HIRED"), assignments);
    }

    @Test
    void notesHaveATypeAndALimit() throws Exception {
        String application = apply(publishedJob(1), email());
        assertTrue(send("POST", application + "/notes", recruiter(), "{\"content\":\"Good CV\"}").body()
                .contains("\"type\":\"PRE_SCREEN\""));
        assertEquals(201, send("POST", application + "/notes", manager(),
                "{\"content\":\"Clear answers\",\"type\":\"INTERVIEW\"}").statusCode());
        String notes = send("GET", application + "/notes", recruiter(), null).body();
        assertTrue(notes.indexOf("Clear answers") < notes.indexOf("Good CV"), notes);
        assertTrue(notes.contains("\"type\":\"INTERVIEW\""), notes);
        assertEquals(400, send("POST", application + "/notes", recruiter(),
                "{\"content\":\"" + "x".repeat(2001) + "\"}").statusCode());

        // Another module's prefix in front of a comment of the maximum length is cut, not refused
        applications.addNote(Long.valueOf(id(application)), 21L, "From email: " + "y".repeat(2000));
        assertTrue(send("GET", application + "/notes", recruiter(), null).body().contains("From email: yyy"));
    }

    @Test
    void interruptedParsingIsResumedAndABrokenCvIsFlagged() throws Exception {
        int cv = number(send("GET", apply(publishedJob(1), email()), recruiter(), null), "cvId");
        String parsed = awaitParsed(cv);

        interrupt(cv);
        resumeParsing.resume();
        assertEquals(parsed, parseStatus(cv));

        // The file is gone: flagged for manual review instead of waiting forever
        jdbc.update("UPDATE cvs SET file_path = '2000/01/missing.pdf' WHERE id = ?", cv);
        interrupt(cv);
        resumeParsing.resume();
        assertEquals("FAILED", parseStatus(cv));
    }

    private void interrupt(int cv) {
        jdbc.update("UPDATE cvs SET parse_status = 'PENDING', updated_at = ? WHERE id = ?",
                OffsetDateTime.now().minusHours(1), cv);
    }

    private int importPdf() throws Exception {
        HttpResponse<String> response = upload("/api/v1/candidates/import", recruiter(), Map.of(), "files",
                List.of("sample-cv.pdf"));
        awaitParsed(number(response, "cvId"));
        return number(response, "candidateId");
    }

    private String awaitParsed(int cv) throws InterruptedException {
        for (int i = 0; i < 100 && "PENDING".equals(parseStatus(cv)); i++) {
            Thread.sleep(100);
        }
        String status = parseStatus(cv);
        assertTrue(List.of("PARSED", "PARTIAL").contains(status), status);
        return status;
    }

    private String parseStatus(int cv) {
        return jdbc.queryForObject("SELECT parse_status FROM cvs WHERE id = ?", String.class, cv);
    }

    private HttpResponse<String> profile(int candidate, String token) throws Exception {
        return send("GET", "/api/v1/candidates/" + candidate, token, null);
    }

    private int download(int candidate, int cv, String token) throws Exception {
        return send("GET", "/api/v1/candidates/" + candidate + "/cvs/" + cv + "/file", token, null).statusCode();
    }

    private static String id(String path) {
        return path.substring(path.lastIndexOf('/') + 1);
    }
}
