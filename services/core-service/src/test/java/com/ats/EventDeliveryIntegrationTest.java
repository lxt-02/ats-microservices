package com.ats;

import com.ats.eventdelivery.application.usecase.ManageFailedEventsUseCase;
import com.ats.shared.messaging.EventMessage;
import com.ats.shared.messaging.FailedEventMessage;
import com.ats.support.CoreApiTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.ObjectMapper;

import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** SRS 5.3.2 and UC-04.10: what core-service saves for the other services, and events they could not process. */
class EventDeliveryIntegrationTest extends CoreApiTest {

    @Autowired
    private JdbcTemplate db;
    @Autowired
    private ObjectMapper json;
    @Autowired
    private ManageFailedEventsUseCase failedEvents;

    @Test
    void eventsAreSavedInOrderWithoutPersonalDataOrSalary() throws Exception {
        String email = email();
        String application = offered(publishedJob(1), email);
        sentOffer(application);
        List<String> messages = db.queryForList("SELECT message FROM outbox_events WHERE record_key = ? ORDER BY id",
                String.class, "application-" + id(application));
        List<String> types = messages.stream().map(message -> json.readValue(message, EventMessage.class).type())
                .toList();
        assertEquals("ApplicationSubmitted", types.getFirst());
        assertEquals("OfferSent", types.getLast());
        assertTrue(types.containsAll(List.of("ApplicationStatusChanged", "InterviewScheduled",
                "OfferApprovalRequested", "OfferApprovalCompleted")), types.toString());
        for (String message : messages) {
            assertFalse(message.contains(email) || message.contains("Test Candidate") || message.contains("40000000")
                    || message.contains("oken"), message);
        }
    }

    @Test
    void aRefusedChangeSavesNoEvent() throws Exception {
        String application = apply(publishedJob(1), email());
        int before = events(application);
        assertEquals(409, send("POST", application + "/move", recruiter(), "{\"toStatus\":\"HIRED\"}").statusCode());
        assertEquals(before, events(application));
    }

    @Test
    void adminsReplayOrDismissFailedEvents() throws Exception {
        String application = apply(publishedJob(1), email());
        EventMessage event = json.readValue(db.queryForObject("SELECT message FROM outbox_events WHERE record_key = ?",
                String.class, "application-" + id(application)), EventMessage.class);
        failedEvents.add(failure(event));
        String admin = token(1, "ADMIN");
        assertEquals(403, send("GET", "/api/v1/failed-events", recruiter(), null).statusCode());
        HttpResponse<String> list = send("GET", "/api/v1/failed-events", admin, null);
        assertTrue(list.body().contains("\"recordKey\":\"application-" + id(application) + "\"")
                && list.body().contains("Mail service is down"), list.body());

        int failure = number(list, "id");
        String replay = "{\"ids\":[" + failure + "]}";
        assertEquals(200, send("POST", "/api/v1/failed-events/replay", admin, replay).statusCode());
        assertEquals(404, send("POST", "/api/v1/failed-events/replay", admin, replay).statusCode());
        assertEquals(2, db.queryForObject("SELECT COUNT(*) FROM outbox_events WHERE event_id = ?", Integer.class,
                event.id()), "the same event once more");

        // It fails again and is given up
        failedEvents.add(failure(event));
        String again = "/api/v1/failed-events/" + number(send("GET", "/api/v1/failed-events", admin, null), "id");
        assertEquals(400, send("POST", again + "/dismiss", admin, "{\"reason\":\" \"}").statusCode());
        assertEquals(200, send("POST", again + "/dismiss", admin, "{\"reason\":\"Told by phone\"}").statusCode());
        assertTrue(send("GET", "/api/v1/failed-events", admin, null).body().contains("\"totalElements\":0"));
    }

    @Test
    void otherServicesActForAUserWithTheRightsOfThatUser() throws Exception {
        String application = apply(publishedJob(1), email());
        String path = "/internal/applications/" + id(application);
        assertEquals(200, internal("GET", path).statusCode());
        assertEquals(200, internal("GET", path + "/cv").statusCode());
        assertEquals(404, internal("GET", "/internal/applications/999999").statusCode());
        assertEquals(401, send("GET", path, recruiter(), null).statusCode());
    }

    private int events(String application) {
        return db.queryForObject("SELECT COUNT(*) FROM outbox_events WHERE record_key = ?", Integer.class,
                "application-" + id(application));
    }

    private static FailedEventMessage failure(EventMessage event) {
        return new FailedEventMessage("notification-service", 3, "Mail service is down", Instant.now(), event);
    }
}
