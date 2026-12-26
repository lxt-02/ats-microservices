package com.ats;

import com.ats.job.application.usecase.ManageJobAlertsUseCase;
import com.ats.support.CoreApiTest;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.net.http.HttpResponse;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Career Site "Get Notified When Jobs Open" (SRS 3.2.1). */
class JobAlertIntegrationTest extends CoreApiTest {

    private static final String ALERTS = "/api/v1/public/job-alerts";

    @Autowired
    private ManageJobAlertsUseCase jobAlerts;
    @Autowired
    private JdbcTemplate db;

    @Test
    void aConfirmedSubscriberHearsOnceAboutMatchingNewJobs() throws Exception {
        publishedJob(1);
        String email = email();
        assertEquals(202, subscribe(email, "null").statusCode());
        assertEquals(202, subscribe(email, "null").statusCode(), "the same wish again");
        long all = id(email, 1);
        subscribe(email, "\"no such job\"");
        long other = id(email, 2);

        HttpResponse<String> mail = internal("GET", "/internal/job-alerts/" + all + "/email");
        assertEquals(email, JsonPath.read(mail.body(), "$.recipientEmail"));
        String link = ALERTS + "/" + JsonPath.read(mail.body(), "$.linkToken");
        assertEquals(false, JsonPath.read(get(link).body(), "$.data.active"));
        assertEquals(404, get(link + "x").statusCode());
        assertEquals(404, get(ALERTS + "/" + other + link.substring(link.indexOf('.'))).statusCode());

        int job = Integer.parseInt(id(publishedJob(1)));
        jobAlerts.sendDue();
        assertEquals(0, due(all), "not confirmed");
        assertEquals(200, send("POST", link + "/confirm", null, null).statusCode());
        db.update("UPDATE job_alerts SET confirmed_at = created_at WHERE id = ?", other);
        jobAlerts.sendDue();
        jobAlerts.sendDue();
        assertEquals(1, due(all));
        assertEquals(0, due(other));
        String news = internal("GET", "/internal/job-alerts/" + all + "/email?jobIds=" + job).body();
        assertEquals(List.of(job), JsonPath.read(news, "$.jobs[*].id"));

        assertEquals(200, send("DELETE", link, null, null).statusCode());
        assertEquals(404, get(link).statusCode());
        assertEquals(404, internal("GET", "/internal/job-alerts/" + all + "/email?jobIds=" + job).statusCode());
        assertEquals(400, subscribe("no-address", "null").statusCode());
    }

    private HttpResponse<String> subscribe(String email, String keyword) throws Exception {
        return send("POST", ALERTS, null, "{\"email\": \"" + email + "\", \"keyword\": " + keyword + "}");
    }

    private HttpResponse<String> get(String path) throws Exception {
        return send("GET", path, null, null);
    }

    private long id(String email, int count) {
        List<Long> ids = db.queryForList("SELECT id FROM job_alerts WHERE email = ? ORDER BY id", Long.class, email);
        assertEquals(count, ids.size());
        return ids.getLast();
    }

    private int due(long alert) {
        return db.queryForObject("SELECT COUNT(*) FROM outbox_events WHERE record_key = ? AND event_type = "
                + "'JobAlertDue'", Integer.class, "job-alert-" + alert);
    }
}
