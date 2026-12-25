package com.ats;

import com.ats.sla.application.event.SlaAlertRaisedEvent;
import com.ats.sla.application.usecase.RaiseSlaAlertsUseCase;
import com.ats.support.CoreApiTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;

import java.net.http.HttpResponse;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** UC-02.24, UC-04.8 and the stage clocks (function 27) over real HTTP. */
@RecordApplicationEvents
class StageTimeLimitIntegrationTest extends CoreApiTest {

    private static final String SETTINGS = "/api/v1/stage-time-limits";
    private static final String OVERDUE = "/api/v1/overdue-applications";

    @Autowired
    private RaiseSlaAlertsUseCase raiseAlerts;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private ApplicationEvents events;

    @Test
    void alertsGoToTheOwnerThenToTheEscalationContactOnce() throws Exception {
        String application = apply(publishedJob(1), email());
        assertEquals(List.of(), levels(application));

        shift(application, "warn_at");
        raiseAlerts.execute();
        raiseAlerts.execute();
        assertEquals(List.of("WARNING"), levels(application));
        assertEquals(RECRUITER, recipient(application, "WARNING"));

        shift(application, "due_at");
        raiseAlerts.execute();
        shift(application, "escalate_at");
        raiseAlerts.execute();
        raiseAlerts.execute();
        assertEquals(List.of("WARNING", "DUE", "ESCALATION"), levels(application));
        assertEquals(MANAGER, recipient(application, "ESCALATION"));

        HttpResponse<String> alerts = send("GET", OVERDUE + "/alerts", manager(), null);
        assertTrue(alerts.body().contains("Test Candidate has been in New for "), alerts.body());
        HttpResponse<String> email = internal("GET", "/internal/sla-alerts/" + alertId(application, "ESCALATION")
                + "/email");
        assertEquals("manager@example.com", text(email, "recipientEmail"));
        assertEquals("Test Job", text(email, "jobTitle"));

        // The next stage has its own clock; the old alerts are gone
        move(application, "CV_SCREENING");
        assertFalse(send("GET", OVERDUE + "/alerts", manager(), null).body().contains("\"applicationId\":"
                + id(application) + ","));
        assertEquals(204, internal("GET", "/internal/sla-alerts/" + alertId(application, "ESCALATION") + "/email")
                .statusCode());
        assertEquals(1, running(application));
    }

    @Test
    void severalInstancesRaiseAnAlertOnce() throws Exception {
        String job = publishedJob(1);
        String first = apply(job, email());
        String second = apply(job, email());
        shift(first, "due_at");
        shift(second, "due_at");
        try (ExecutorService threads = Executors.newFixedThreadPool(8)) {
            Callable<Void> check = () -> {
                raiseAlerts.execute();
                return null;
            };
            for (var result : threads.invokeAll(java.util.Collections.nCopies(8, check))) {
                result.get();
            }
        }
        assertEquals(1, alertRows(first));
        assertEquals(1, alertRows(second));
    }

    @Test
    void theWorklistShowsOnlyUrgentApplicationsOfTheUsersJobs() throws Exception {
        String other = token(77, "RECRUITER");
        String job = publishedJob(1, other);
        String later = apply(job, email());
        String sooner = apply(job, email());
        apply(job, email());
        assertEquals(0, number(send("GET", OVERDUE, other, null), "totalElements"));
        shift(sooner, "due_at");
        shift(later, "warn_at");

        HttpResponse<String> list = send("GET", OVERDUE, other, null);
        assertEquals(2, number(list, "totalElements"), list.body());
        assertTrue(list.body().indexOf("\"applicationId\":" + id(sooner) + ",")
                < list.body().indexOf("\"applicationId\":" + id(later) + ","), list.body());
        assertTrue(list.body().contains("\"overdue\":true") && list.body().contains("\"overdue\":false"), list.body());
        assertTrue(list.body().contains("\"ownerRole\":\"RECRUITER\""), list.body());
        assertFalse(send("GET", OVERDUE, recruiter(), null).body().contains("\"applicationId\":" + id(sooner) + ","));
        assertEquals(403, send("GET", OVERDUE, token(5, "CANDIDATE"), null).statusCode());

        // Final states have no clock
        expect(send("POST", sooner + "/move", other, "{\"toStatus\":\"CV_SCREENING\"}"), "CV_SCREENING");
        expect(send("POST", sooner + "/move", other, "{\"toStatus\":\"REJECTED\"}"), "REJECTED");
        assertEquals(0, running(sooner));
        assertEquals(1, number(send("GET", OVERDUE, other, null), "totalElements"));
        // Reopening starts a new one
        expect(send("POST", sooner + "/reopen", other, "{}"), "CV_SCREENING");
        assertEquals(1, running(sooner));
    }

    @Test
    void theClockFollowsTheInterview() throws Exception {
        String application = apply(publishedJob(1), email());
        move(application, "CV_SCREENING", "CV_PASSED");
        Instant start = freeSlot();
        int interview = number(scheduled(technical(application, freeInterviewer(), start)), "id");
        assertEquals(start.plus(Duration.ofHours(1)), time(application, "starts_at"));

        Instant moved = start.plus(Duration.ofDays(3));
        assertEquals(200, send("PUT", "/api/v1/interviews/" + interview, recruiter(),
                "{\"scheduledAt\":\"" + moved + "\",\"durationMinutes\":30}").statusCode());
        assertEquals(moved.plus(Duration.ofMinutes(30)), time(application, "starts_at"));

        Instant before = Instant.now();
        assertEquals(200, send("POST", "/api/v1/interviews/" + interview + "/cancel", recruiter(),
                "{\"reason\":\"Panel is ill\"}").statusCode());
        Instant restarted = time(application, "starts_at");
        assertTrue(!restarted.isBefore(before.minusMillis(1)) && !restarted.isAfter(Instant.now()),
                restarted.toString());
        assertEquals(1, running(application));
    }

    @Test
    void newLimitsApplyToNewClocksOnly() throws Exception {
        String admin = token(1, "ADMIN");
        String job = publishedJob(1);
        String old = apply(job, email());
        Instant due = time(old, "due_at");
        try {
            HttpResponse<String> saved = send("PUT", SETTINGS, admin, settings("16", "true", "{}"));
            assertEquals(200, saved.statusCode(), saved.body());
            assertEquals(due, time(old, "due_at"));
            assertNotEquals(due, time(apply(job, email()), "due_at"));

            assertEquals(200, send("PUT", SETTINGS, admin, settings("16", "false", "{}")).statusCode());
            assertEquals(0, running(apply(job, email())));

            for (String limit : List.of("0", "401", "2.5", "null")) {
                HttpResponse<String> refused = send("PUT", SETTINGS, admin, settings(limit, "true", "{}"));
                assertEquals(400, refused.statusCode(), refused.body());
                assertTrue(refused.body().contains("SLA_R1"), refused.body());
            }
            assertEquals(403, send("GET", SETTINGS, recruiter(), null).statusCode());
        } finally {
            HttpResponse<String> restored = send("PUT", SETTINGS, admin,
                    settings("8", "true", "{\"2026-01-01\":\"New Year\"}"));
            assertTrue(restored.body().contains("New Year"), restored.body());
        }
    }

    private static String settings(String newLimit, String newEnabled, String holidays) {
        return """
                {"stages":[
                  {"stage":"NEW","limitHours":%s,"enabled":%s,"escalationContact":"HIRING_MANAGER"},
                  {"stage":"CV_SCREENING","limitHours":24,"escalationContact":"HIRING_MANAGER"},
                  {"stage":"CV_PASSED","limitHours":24,"escalationContact":"HIRING_MANAGER"},
                  {"stage":"TECHNICAL_INTERVIEW","limitHours":16,"escalationContact":"HIRING_MANAGER"},
                  {"stage":"TECH_PASSED","limitHours":24,"escalationContact":"HIRING_MANAGER"},
                  {"stage":"HM_INTERVIEW","limitHours":16,"escalationContact":"HR_DIRECTOR"},
                  {"stage":"OFFERED","limitHours":40,"escalationContact":"HIRING_MANAGER"}],
                 "workingDays":["MONDAY","TUESDAY","WEDNESDAY","THURSDAY","FRIDAY"],
                 "workingHours":[{"start":"08:30","end":"12:00"},{"start":"13:00","end":"17:30"}],
                 "holidays":%s}
                """.formatted(newLimit, newEnabled, holidays);
    }

    /** This time of the running clock, and the ones before it, have passed. */
    private void shift(String application, String column) {
        Instant now = Instant.now();
        for (String each : List.of("warn_at", "due_at", "escalate_at")) {
            jdbc.update("UPDATE sla_clocks SET " + each + " = ? WHERE application_id = ? AND stopped_at IS NULL",
                    Timestamp.from(now.minusSeconds(60)), Long.valueOf(id(application)));
            if (each.equals(column)) {
                return;
            }
        }
    }

    private List<String> levels(String application) {
        return events.stream(SlaAlertRaisedEvent.class)
                .filter(event -> event.applicationId().equals(Long.valueOf(id(application))))
                .map(SlaAlertRaisedEvent::level).toList();
    }

    private Long recipient(String application, String level) {
        return alert(application, level).recipientUserId();
    }

    private Long alertId(String application, String level) {
        return alert(application, level).alertId();
    }

    private SlaAlertRaisedEvent alert(String application, String level) {
        return events.stream(SlaAlertRaisedEvent.class)
                .filter(event -> event.applicationId().equals(Long.valueOf(id(application)))
                        && event.level().equals(level)).findFirst().orElseThrow();
    }

    private int alertRows(String application) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM sla_alerts a JOIN sla_clocks c ON c.id = a.clock_id "
                + "WHERE c.application_id = ?", Integer.class, Long.valueOf(id(application)));
    }

    private int running(String application) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM sla_clocks WHERE application_id = ? AND stopped_at IS NULL",
                Integer.class, Long.valueOf(id(application)));
    }

    private Instant time(String application, String column) {
        return jdbc.queryForObject("SELECT " + column + " FROM sla_clocks WHERE application_id = ? "
                + "AND stopped_at IS NULL", Timestamp.class, Long.valueOf(id(application))).toInstant();
    }
}
