package com.ats;

import com.ats.support.CoreApiTest;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;

import java.net.http.HttpResponse;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** SRS entity 18, UC-04.7 and NFR-SEC-05. */
class AuditLogIntegrationTest extends CoreApiTest {

    private static final String LOG = "/api/v1/audit-logs";

    @Test
    void theLogShowsWhoChangedWhatWithoutPersonalData() throws Exception {
        String email = email();
        String application = apply(publishedJob(1), email);
        assertEquals(200, send("POST", application + "/move", recruiter(), "{\"toStatus\":\"CV_SCREENING\"}")
                .statusCode());

        String log = log("?entityType=APPLICATION&entityId=" + id(application));
        assertEquals(List.of("UPDATE", "CREATE"), JsonPath.read(log, "$.data.items[*].action"));
        assertEquals("[{\"field\":\"status\",\"oldValue\":\"NEW\",\"newValue\":\"CV_SCREENING\"}]",
                JsonPath.parse((Object) JsonPath.read(log, "$.data.items[0].changes[?(@.field == 'status')]"))
                        .jsonString());
        assertTrue((Integer) JsonPath.read(log, "$.data.items[0].userId") > 0);
        assertEquals("127.0.0.1", JsonPath.read(log, "$.data.items[0].ipAddress"));

        String candidates = log("?entityType=CANDIDATE&action=CREATE&size=100");
        assertTrue(candidates.contains("(hidden)"));
        assertFalse(candidates.contains(email) || candidates.contains("Test Candidate"), candidates);
    }

    @Test
    void settingsShowTheOldAndTheNewValue() throws Exception {
        HttpResponse<String> before = send("GET", "/api/v1/privacy/settings", admin(), null);
        assertEquals(200, before.statusCode(), before.body());
        int months = JsonPath.read(before.body(), "$.data.talentPoolMonths");
        int days = JsonPath.read(before.body(), "$.data.daysWithoutConsent");
        int due = JsonPath.read(before.body(), "$.data.requestDueDays");
        assertEquals(200, send("PUT", "/api/v1/privacy/settings", admin(),
                "{\"daysWithoutConsent\":" + (days + 1) + ",\"talentPoolMonths\":" + months + ",\"requestDueDays\":"
                        + due + "}").statusCode());
        String log = log("?entityType=PRIVACY_SETTINGS");
        String old = JsonPath.read(log, "$.data.items[0].changes[0].oldValue");
        String now = JsonPath.read(log, "$.data.items[0].changes[0].newValue");
        assertTrue(old.contains(String.valueOf(days)) && now.contains(String.valueOf(days + 1)), log);
    }

    @Test
    void aRefusedRequestIsLoggedAndOnlyAdminsReadTheLog() throws Exception {
        assertEquals(403, send("GET", LOG, recruiter(), null).statusCode());
        String log = log("?action=ACCESS_DENIED&from=2020-01-01&to=2099-12-31");
        assertEquals("GET " + LOG, JsonPath.read(log, "$.data.items[0].changes[0].newValue"));
        assertEquals(400, send("GET", LOG + "?action=STRANGE", admin(), null).statusCode());
    }

    private String admin() {
        return token(1, "ADMIN");
    }

    private String log(String query) throws Exception {
        HttpResponse<String> response = send("GET", LOG + query, admin(), null);
        assertEquals(200, response.statusCode(), response.body());
        return response.body();
    }
}
