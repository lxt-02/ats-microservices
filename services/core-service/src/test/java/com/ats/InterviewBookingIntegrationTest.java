package com.ats;

import com.ats.interview.application.event.InterviewReminderDueEvent;
import com.ats.interview.application.usecase.RemindInterviewsUseCase;
import com.ats.support.CoreApiTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;

import java.net.http.HttpResponse;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** UC-02.21 and UC-01.13 over real HTTP: slots, invitations, booking, moving once, reminders. */
@RecordApplicationEvents
class InterviewBookingIntegrationTest extends CoreApiTest {

    private static final int HOUR = 3600;

    @Autowired
    private RemindInterviewsUseCase reminders;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private ApplicationEvents events;

    @Test
    void theCandidateBooksAndMovesTheInterviewOnce() throws Exception {
        String job = publishedJob(1);
        String application = screened(job);
        Instant start = freeSlot().plus(3, ChronoUnit.DAYS);
        List<Integer> slots = publish(job, freeInterviewer(), start, start.plusSeconds(HOUR),
                start.plusSeconds(2 * HOUR));
        String link = invite(job, application);
        assertEquals(slots, slotIds(get(link)));
        // Opening the link changed nothing
        expect(send("GET", application, recruiter(), null), "CV_PASSED");

        HttpResponse<String> booked = choose(link, slots.get(0));
        assertEquals(200, booked.statusCode(), booked.body());
        assertTrue(booked.body().contains("\"canReschedule\":true"), booked.body());
        expect(send("GET", application, recruiter(), null), "TECHNICAL_INTERVIEW");
        // Whoever else is invited does not see the slot any more
        String other = invite(job, screened(job));
        assertEquals(slots.subList(1, 3), slotIds(get(other)));

        // The other candidate is faster: the first booking stays and the move is not used up
        assertEquals(200, choose(other, slots.get(1)).statusCode());
        HttpResponse<String> taken = choose(link, slots.get(1));
        assertEquals(409, taken.statusCode(), taken.body());
        assertTrue(taken.body().contains("SLOT_R1"), taken.body());
        assertEquals(200, choose(link, slots.get(2)).statusCode());

        // The first slot is free again, but a second move is not possible
        HttpResponse<String> again = choose(link, slots.get(0));
        assertEquals(409, again.statusCode(), again.body());
        assertTrue(again.body().contains("SLOT_R4"), again.body());
        assertEquals(List.of(slots.get(0)), slotIds(get(other)));
        assertEquals(1, number(send("GET", "/api/v1/interviews?applicationId=" + id(application), recruiter(), null),
                "totalElements"));
    }

    /** NFR-PERF-07. */
    @Test
    void manyCandidatesForOneSlotAtTheSameMoment() throws Exception {
        String job = publishedJob(1);
        int slot = publish(job, freeInterviewer(), freeSlot()).get(0);
        List<Callable<HttpResponse<String>>> requests = new ArrayList<>();
        for (int i = 0; i < 50; i++) {
            String link = invite(job, screened(job));
            requests.add(() -> choose(link, slot));
        }
        List<Integer> codes = together(requests);
        assertEquals(200, codes.get(0), codes.toString());
        assertEquals(49, Collections.frequency(codes, 409), codes.toString());
        assertEquals(1, number(send("GET", "/api/v1/interviews?jobId=" + id(job), recruiter(), null),
                "totalElements"));
    }

    @Test
    void oneCandidateCannotTakeTwoSlotsAtTheSameMoment() throws Exception {
        String job = publishedJob(1);
        for (int round = 0; round < 5; round++) {
            Instant start = freeSlot();
            List<Integer> slots = publish(job, freeInterviewer(), start);
            slots.addAll(publish(job, freeInterviewer(), start));
            String application = screened(job);
            String link = invite(job, application);
            // Too close to the start to move it, or another interviewer: the second click is refused
            assertEquals(List.of(200, 409), together(List.of(
                    () -> choose(link, slots.get(slots.size() - 1)), () -> choose(link, slots.get(slots.size() - 2)))));
        }
    }

    @Test
    void slotsAndInterviewsOfAnInterviewerNeverOverlap() throws Exception {
        String job = publishedJob(1);
        String interviewer = freeInterviewer();
        Instant nine = freeSlot().plus(2, ChronoUnit.DAYS);
        scheduled(technical(screened(job), interviewer, nine));

        // Another job: busy, with no word about the first one (BRULE-01), and nothing is saved
        String otherJob = publishedJob(1);
        HttpResponse<String> refused = publishRequest(otherJob, interviewer.toUpperCase(), nine.minusSeconds(HOUR),
                nine.plusSeconds(HOUR / 2));
        assertEquals(409, refused.statusCode(), refused.body());
        assertTrue(refused.body().contains("The interviewer is busy at"), refused.body());
        assertFalse(refused.body().contains("Test Job"), refused.body());
        assertEquals(List.of(), slotIds(slots(otherJob)));

        // Back to back is fine; a manual interview cannot use the time of an open slot
        List<Integer> slots = publish(otherJob, interviewer, nine.plusSeconds(HOUR));
        assertEquals(409, technical(screened(job), interviewer, nine.plusSeconds(HOUR)).statusCode());
        assertEquals(200, send("POST", "/api/v1/interview-slots/" + slots.get(0) + "/cancel", recruiter(), null)
                .statusCode());
        scheduled(technical(screened(job), interviewer, nine.plusSeconds(HOUR)));
        assertEquals(409, send("POST", "/api/v1/interview-slots/" + slots.get(0) + "/cancel", recruiter(), null)
                .statusCode());
    }

    @Test
    void publishingTheSameTimeTwiceAtTheSameMoment() throws Exception {
        for (int round = 0; round < 5; round++) {
            String job = publishedJob(1);
            String interviewer = freeInterviewer();
            Instant start = freeSlot();
            uploadTemplate();
            assertEquals(List.of(201, 409), together(List.of(
                    () -> publishRequest(job, interviewer, start),
                    () -> publishRequest(job, interviewer, start.plusSeconds(HOUR / 2)))));
        }
    }

    @Test
    void thePreviewMarksBusyTimesAndWeekends() throws Exception {
        String job = publishedJob(1);
        String interviewer = freeInterviewer();
        LocalDate friday = LocalDate.now().plusDays(7);
        while (friday.getDayOfWeek().getValue() != 5) {
            friday = friday.plusDays(1);
        }
        // 10:15 in Vietnam
        publish(job, interviewer, Instant.parse(friday + "T03:15:00Z"));
        String request = """
                {"jobId":%s,"round":"TECHNICAL","interviewerEmail":"%s","from":"%s","to":"%s","dailyStart":"09:00",
                 "dailyEnd":"%s"}""";
        HttpResponse<String> preview = send("POST", "/api/v1/interview-slots/preview", recruiter(),
                request.formatted(id(job), interviewer, friday, friday.plusDays(1), "12:00"));
        assertEquals(200, preview.statusCode(), preview.body());
        // 09:00 and 10:15 on both days
        assertEquals(4, count(preview, "startsAt\":"));
        assertEquals(1, count(preview, "interviewer is busy"));
        assertEquals(1, count(preview, "\"selected\":true"));
        assertEquals(400, send("POST", "/api/v1/interview-slots/preview", recruiter(),
                request.formatted(id(job), interviewer, friday, friday.plusDays(30), "12:00")).statusCode());
        assertEquals(400, send("POST", "/api/v1/interview-slots/preview", recruiter(),
                request.formatted(id(job), interviewer, friday, friday, "09:30")).statusCode());
    }

    @Test
    void anInvitationNeedsTheRightStageAndItsRecruiter() throws Exception {
        String job = publishedJob(1);
        String application = apply(job, email());
        assertEquals(409, inviteRequest(job, application, recruiter()).statusCode());
        move(application, "CV_SCREENING", "CV_PASSED");
        assertEquals(403, inviteRequest(job, application, token(99, "RECRUITER")).statusCode());
        assertEquals(400, inviteRequest(publishedJob(1), application, recruiter()).statusCode());

        HttpResponse<String> invited = inviteRequest(job, application, recruiter());
        assertTrue(invited.body().contains("There are 0 open slots for 1 candidates."), invited.body());
        String first = link(number(invited, "id"));
        String second = invite(job, application);
        // The new invitation replaces the first one
        assertEquals(409, get(first).statusCode());
        assertEquals(200, get(second).statusCode());

        assertEquals(200, send("POST", second + "/none-suitable", null, null).statusCode());
        assertTrue(send("GET", "/api/v1/interview-invitations?jobId=" + id(job), recruiter(), null).body()
                .contains("UNSUITABLE"));
        // Planned by hand meanwhile
        scheduled(technical(application, freeInterviewer(), freeSlot()));
        HttpResponse<String> late = get(second);
        assertEquals(409, late.statusCode(), late.body());
        assertTrue(late.body().contains("SLOT_R3"), late.body());
        assertEquals(409, get("/api/v1/public/interview-bookings/unknown").statusCode());
    }

    @Test
    void theLimitsOfTheBooking() throws Exception {
        String job = publishedJob(1);
        Instant now = Instant.now();
        List<Integer> slots = publish(job, freeInterviewer(), now.plusSeconds(3 * HOUR), now.plusSeconds(5 * HOUR));
        String application = screened(job);
        String link = invite(job, application);
        // Starts in less than 4 hours
        assertEquals(List.of(slots.get(1)), slotIds(get(link)));
        assertEquals(409, choose(link, slots.get(0)).statusCode());
        HttpResponse<String> booked = choose(link, slots.get(1));
        assertTrue(booked.body().contains("\"canReschedule\":false"), booked.body());

        String expired = invite(job, screened(job));
        jdbc.update("UPDATE booking_invitations SET expires_at = ? WHERE id = (SELECT MAX(id) FROM "
                + "booking_invitations WHERE job_id = ?)", Timestamp.from(now), Long.valueOf(id(job)));
        assertEquals(409, get(expired).statusCode());
    }

    @Test
    void aRejectedCandidateFreesTheSlotButARecruiterWhoCancelsDoesNot() throws Exception {
        String job = publishedJob(1);
        Instant start = freeSlot();
        List<Integer> slots = publish(job, freeInterviewer(), start, start.plusSeconds(HOUR));
        String rejected = screened(job);
        assertEquals(200, choose(invite(job, rejected), slots.get(0)).statusCode());
        String cancelled = screened(job);
        String link = invite(job, cancelled);
        assertEquals(200, choose(link, slots.get(1)).statusCode());

        move(rejected, "REJECTED");
        int interview = number(send("GET", "/api/v1/interviews?applicationId=" + id(cancelled), recruiter(), null),
                "id");
        expect(send("POST", "/api/v1/interviews/" + interview + "/cancel", recruiter(), "{}"), "CANCELLED");
        assertEquals(409, get(link).statusCode());
        assertEquals(List.of(slots.get(0)), slotIds(get(invite(job, cancelled))));
    }

    @Test
    void remindersAreSentOnceAndNotForAnOldTime() throws Exception {
        String job = publishedJob(1);
        Instant now = Instant.now();
        int interview = number(scheduled(technical(screened(job), freeInterviewer(), now.plusSeconds(30 * HOUR))),
                "id");
        reminders.execute();
        assertEquals(List.of(), reminded(interview));

        // As if it had been planned long ago and now starts in 20 hours
        jdbc.update("UPDATE interviews SET scheduled_at = ?, planned_at = ? WHERE id = ?",
                Timestamp.from(now.plusSeconds(20 * HOUR)), Timestamp.from(now.minusSeconds(100 * HOUR)), interview);
        reminders.execute();
        reminders.execute();
        assertEquals(List.of(24), reminded(interview));

        // Moved to a time in 1.5 hours: the invitation was just sent, no reminder
        assertEquals(200, send("PUT", "/api/v1/interviews/" + interview, recruiter(),
                "{\"scheduledAt\":\"" + now.plusSeconds(HOUR * 3 / 2) + "\",\"durationMinutes\":60}").statusCode());
        reminders.execute();
        assertEquals(List.of(24), reminded(interview));
        jdbc.update("UPDATE interviews SET planned_at = ?, reminder_stage = 1 WHERE id = ?",
                Timestamp.from(now.minusSeconds(100 * HOUR)), interview);
        reminders.execute();
        assertEquals(List.of(24, 2), reminded(interview));
    }

    private List<Integer> reminded(int interview) {
        return events.stream(InterviewReminderDueEvent.class).filter(event -> event.interviewId() == interview)
                .map(InterviewReminderDueEvent::hoursBefore).toList();
    }

    private String screened(String job) throws Exception {
        String application = apply(job, email());
        move(application, "CV_SCREENING", "CV_PASSED");
        return application;
    }

    private List<Integer> publish(String job, String interviewer, Instant... starts) throws Exception {
        uploadTemplate();
        HttpResponse<String> response = scheduled(publishRequest(job, interviewer, starts));
        return slotIds(response);
    }

    private HttpResponse<String> publishRequest(String job, String interviewer, Instant... starts) throws Exception {
        String times = Stream.of(starts).map(start -> "\"" + start + "\"").collect(Collectors.joining(","));
        return send("POST", "/api/v1/interview-slots", recruiter(), """
                {"jobId":%s,"round":"TECHNICAL","interviewerName":"Panel","interviewerEmail":"%s","slotMinutes":60,
                 "location":"Room 1","startTimes":[%s]}
                """.formatted(id(job), interviewer, times));
    }

    private HttpResponse<String> slots(String job) throws Exception {
        return send("GET", "/api/v1/interview-slots?jobId=" + id(job), recruiter(), null);
    }

    private HttpResponse<String> inviteRequest(String job, String application, String token) throws Exception {
        return send("POST", "/api/v1/interview-invitations", token,
                "{\"jobId\":%s,\"round\":\"TECHNICAL\",\"applicationIds\":[%s]}".formatted(id(job), id(application)));
    }

    private String invite(String job, String application) throws Exception {
        return link(number(scheduled(inviteRequest(job, application, recruiter())), "id"));
    }

    private String link(int invitation) throws Exception {
        return "/api/v1/public/interview-bookings/"
                + text(internal("/internal/interview-invitations/" + invitation + "/email"), "linkToken");
    }

    private HttpResponse<String> get(String link) throws Exception {
        return send("GET", link, null, null);
    }

    private HttpResponse<String> choose(String link, int slot) throws Exception {
        return send("POST", link, null, "{\"slotId\":" + slot + "}");
    }

    /** The ids of the slots in the answer, in order. */
    private static List<Integer> slotIds(HttpResponse<String> response) {
        assertTrue(response.statusCode() < 300, response.body());
        Matcher matcher = Pattern.compile("\"id\":(\\d+)").matcher(response.body());
        List<Integer> ids = new ArrayList<>();
        while (matcher.find()) {
            ids.add(Integer.parseInt(matcher.group(1)));
        }
        return ids;
    }

    private static int count(HttpResponse<String> response, String part) {
        return response.body().split(Pattern.quote(part), -1).length - 1;
    }
}
