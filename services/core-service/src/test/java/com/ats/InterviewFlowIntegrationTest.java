package com.ats;

import com.ats.support.CoreApiTest;
import org.junit.jupiter.api.Test;

import java.net.http.HttpResponse;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Interviews over real HTTP: the interviewer's calendar (BRULE-21) and the moves that follow (SRS 1.7). */
class InterviewFlowIntegrationTest extends CoreApiTest {

    @Test
    void anInterviewerIsNeverBookedTwiceAtTheSameTime() throws Exception {
        String interviewer = freeInterviewer();
        Instant ten = freeSlot();
        String first = screened();
        int interview = number(scheduled(technical(first, interviewer, ten)), "id");

        // Another job, other letter case, half an hour later: still busy, and nothing about the other job is told
        String second = screened();
        HttpResponse<String> busy = technical(second, interviewer.toUpperCase(), ten.plus(30, ChronoUnit.MINUTES));
        assertEquals(409, busy.statusCode(), busy.body());
        assertTrue(busy.body().contains("INTERVIEW_R12") && busy.body().contains("The interviewer is busy at"),
                busy.body());
        assertFalse(busy.body().contains("Test Job"), busy.body());
        expect(send("GET", second, recruiter(), null), "CV_PASSED");

        // Right after it is fine, moving it back is not, moving the first one a little is
        int later = number(scheduled(technical(second, interviewer, ten.plus(1, ChronoUnit.HOURS))), "id");
        assertEquals(409, reschedule(later, ten.plus(59, ChronoUnit.MINUTES)).statusCode());
        assertEquals(200, reschedule(interview, ten.minus(10, ChronoUnit.MINUTES)).statusCode());

        // A cancelled interview frees the time
        expect(send("POST", "/api/v1/interviews/" + interview + "/cancel", recruiter(), "{}"), "CANCELLED");
        assertEquals(200, reschedule(later, ten).statusCode());
    }

    @Test
    void oneRequestCannotBookTheSameTimeTwice() throws Exception {
        String first = screened();
        String second = screened();
        Instant time = freeSlot();
        HttpResponse<String> response = send("POST", "/api/v1/interviews", recruiter(), """
                {"round":"TECHNICAL","interviewerName":"Panel","interviewerEmail":"%s","candidates":[
                 {"applicationId":%s,"scheduledAt":"%s"},{"applicationId":%s,"scheduledAt":"%s"}]}
                """.formatted(freeInterviewer(), id(first), time, id(second), time));
        assertEquals(409, response.statusCode(), response.body());
        // All or nothing
        expect(send("GET", first, recruiter(), null), "CV_PASSED");
    }

    @Test
    void twoRecruitersCannotBookTheSameTimeAtOnce() throws Exception {
        for (int round = 0; round < 5; round++) {
            String interviewer = freeInterviewer();
            Instant time = freeSlot();
            List<CompletableFuture<Integer>> requests = Stream.of(screened(), screened())
                    .map(application -> CompletableFuture.supplyAsync(() -> {
                        try {
                            return technical(application, interviewer, time).statusCode();
                        } catch (Exception ex) {
                            throw new IllegalStateException(ex);
                        }
                    })).toList();
            assertEquals(List.of(201, 409), requests.stream().map(CompletableFuture::join).sorted().toList());
        }
    }

    @Test
    void theHiringManagersCalendarCountsAcrossRounds() throws Exception {
        String application = screened();
        int interview = number(scheduled(technical(application, freeInterviewer(), freeSlot())), "id");
        expect(importResult(interview, "Pass"), "COMPLETED");

        Instant time = freeSlot();
        scheduled(technical(screened(), "manager@example.com", time));
        assertEquals(409, hmInterview(application, time).statusCode());
        scheduled(hmInterview(application, freeSlot()));
        expect(send("GET", application, recruiter(), null), "HM_INTERVIEW");
    }

    @Test
    void theImportedResultMovesTheCard() throws Exception {
        String passed = screened();
        int interview = number(scheduled(technical(passed, freeInterviewer(), freeSlot())), "id");
        expect(send("GET", passed, recruiter(), null), "TECHNICAL_INTERVIEW");
        expect(importResult(interview, "Pass"), "COMPLETED");
        HttpResponse<String> detail = send("GET", passed, recruiter(), null);
        expect(detail, "TECH_PASSED");
        assertTrue(detail.body().contains("Technical interview result imported: Pass, score 7/10"), detail.body());

        // The same result again only replaces the notes; the opposite one comes too late
        expect(importResult(interview, "Pass"), "COMPLETED");
        HttpResponse<String> late = importResult(interview, "Fail");
        assertEquals(409, late.statusCode(), late.body());
        assertTrue(late.body().contains("INTERVIEW_R13"), late.body());
        expect(send("GET", passed, recruiter(), null), "TECH_PASSED");
    }

    @Test
    void aWrongFailIsCorrectedAfterReopening() throws Exception {
        String application = screened();
        int interview = number(scheduled(technical(application, freeInterviewer(), freeSlot())), "id");
        expect(importResult(interview, "Fail"), "COMPLETED");
        expect(send("GET", application, recruiter(), null), "REJECTED");
        assertEquals(409, importResult(interview, "Pass").statusCode());

        expect(send("POST", application + "/reopen", recruiter(), "{}"), "TECHNICAL_INTERVIEW");
        expect(importResult(interview, "Pass"), "COMPLETED");
        expect(send("GET", application, recruiter(), null), "TECH_PASSED");
    }

    @Test
    void afterReopeningTheNewInterviewCounts() throws Exception {
        String application = screened();
        int old = number(scheduled(technical(application, freeInterviewer(), freeSlot())), "id");
        expect(importResult(old, "Fail"), "COMPLETED");
        expect(send("POST", application + "/reopen", recruiter(), "{}"), "TECHNICAL_INTERVIEW");
        int retry = number(scheduled(technical(application, freeInterviewer(), freeSlot())), "id");

        assertEquals(409, importResult(old, "Pass").statusCode());
        expect(importResult(retry, "Pass"), "COMPLETED");
        expect(send("GET", application, recruiter(), null), "TECH_PASSED");
    }

    @Test
    void interviewStagesAreNotReachedByDragging() throws Exception {
        String application = screened();
        assertTrue(send("GET", application, recruiter(), null).body().contains("\"allowedMoves\":[]"));
        refusedDrag(application, "TECHNICAL_INTERVIEW");

        int interview = number(scheduled(technical(application, freeInterviewer(), freeSlot())), "id");
        assertTrue(send("GET", application, recruiter(), null).body().contains("\"allowedMoves\":[\"REJECTED\"]"));
        refusedDrag(application, "TECH_PASSED");
        expect(importResult(interview, "Pass"), "COMPLETED");
        refusedDrag(application, "HM_INTERVIEW");
    }

    private void refusedDrag(String application, String stage) throws Exception {
        HttpResponse<String> refused = send("POST", application + "/move", recruiter(),
                "{\"toStatus\":\"" + stage + "\"}");
        assertEquals(409, refused.statusCode(), refused.body());
        assertTrue(refused.body().contains("APPLICATION_R11"), refused.body());
    }

    private HttpResponse<String> reschedule(int interview, Instant time) throws Exception {
        return send("PUT", "/api/v1/interviews/" + interview, recruiter(),
                "{\"scheduledAt\":\"" + time + "\",\"durationMinutes\":60}");
    }

    /** An application on its own job that passed the CV screening. */
    private String screened() throws Exception {
        String application = apply(publishedJob(1), email());
        move(application, "CV_SCREENING", "CV_PASSED");
        return application;
    }
}
