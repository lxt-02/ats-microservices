package com.ats;

import com.ats.matching.application.event.JobInvitationSentEvent;
import com.ats.matching.application.usecase.CalculateMatchScoresUseCase;
import com.ats.support.CoreApiTest;
import com.ats.support.RecordedEvents;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.net.http.HttpResponse;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** UC-02.22, UC-02.23 and function 26 over real HTTP. Skills: 1 Java, 2 Spring Boot, 3 PostgreSQL, 4 MySQL, 7 React. */
class MatchingIntegrationTest extends CoreApiTest {

    private static final String POOL = "talentPoolConsent";

    @Autowired
    private CalculateMatchScoresUseCase calculate;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private RecordedEvents events;

    @BeforeEach
    void clearEvents() {
        events.clear();
    }

    @Test
    void applicationsAreRankedAndExplained() throws Exception {
        String job = job("[1,2,3,4]", "[]", 2, recruiter());
        String low = apply(job, email());
        String high = apply(job, email());
        String equalButLater = apply(job, email());
        profile(low, "[]", "0");
        profile(high, "[1,2,3]", "1.5");
        profile(equalButLater, "[1,2,3]", "1.5");

        // 75 x 3/4 + 25 x 3/4
        HttpResponse<String> ranked = awaitScores(job, 75, 75, 0);
        assertTrue(position(ranked, high) < position(ranked, equalButLater), ranked.body());
        assertTrue(position(ranked, equalButLater) < position(ranked, low), ranked.body());
        assertTrue(ranked.body().contains("\"missingSkills\":[\"MySQL\"]"), ranked.body());
        assertTrue(ranked.body().contains("\"experienceYears\":1.5"), ranked.body());
        assertEquals(1, number(ranked, "formulaVersion"));

        // A low score changes nothing (BRULE-24)
        expect(send("GET", low, recruiter(), null), "NEW");
        assertEquals(3, number(ranked, "totalElements"));
        assertEquals(403, send("GET", job + "/ranked-applications", token(77, "RECRUITER"), null).statusCode());
        assertEquals(403, send("GET", job + "/ranked-applications", manager(), null).statusCode());
    }

    @Test
    void changingTheRequirementsRecalculatesOpenApplications() throws Exception {
        String job = job("[1,4]", "[]", null, recruiter());
        String open = apply(job, email());
        String closed = apply(job, email());
        profile(open, "[1]", null);
        profile(closed, "[1]", null);
        awaitScores(job, 50, 50);
        move(closed, "CV_SCREENING", "REJECTED");

        update(job, "[1,4]", "[4]", null);
        awaitScores(job, 75, 50);
        // Reopened: it catches up
        expect(send("POST", closed + "/reopen", recruiter(), "{}"), "CV_SCREENING");
        awaitScores(job, 75, 75);

        HttpResponse<String> shown = send("GET", job, recruiter(), null);
        assertTrue(shown.body().contains("\"name\":\"MySQL\",\"category\":\"Database\",\"level\":\"PREFERRED\""),
                shown.body());
        assertEquals(400, send("POST", "/api/v1/jobs", recruiter(), jobForm("[1]", "[4]", null, null)).statusCode());
        assertEquals(400, send("POST", "/api/v1/jobs", recruiter(), jobForm("[1]", "[]", 31, null)).statusCode());
    }

    @Test
    void aCvThatIsBeingParsedHasNoScoreAndAnUnreadableExperienceIsMarked() throws Exception {
        String job = job("[1]", "[]", 2, recruiter());
        String application = apply(job, email());
        profile(application, "[1]", null);
        jdbc.update("UPDATE candidates SET experience_months = NULL, experience_entered = FALSE WHERE id = ?",
                candidateOf(application));
        profile(application, "[1]", null);
        HttpResponse<String> incomplete = awaitScores(job, 75);
        assertTrue(incomplete.body().contains("\"incomplete\":true"), incomplete.body());

        profile(application, "[1]", "2");
        assertTrue(awaitScores(job, 100).body().contains("\"incomplete\":false"));

        jdbc.update("UPDATE cvs SET parse_status = 'PENDING' WHERE candidate_id = ?", candidateOf(application));
        HttpResponse<String> pending = send("GET", job + "/ranked-applications", recruiter(), null);
        assertTrue(pending.body().contains("\"calculating\":true") && !pending.body().contains("\"score\""),
                pending.body());
    }

    @Test
    void whatWasLeftBehindIsCalculatedLater() throws Exception {
        String job = job("[1,4]", "[]", null, recruiter());
        String application = apply(job, email());
        profile(application, "[1]", null);
        awaitScores(job, 50);
        // As if the service had stopped before the background run
        jdbc.update("INSERT INTO candidate_skills (candidate_id, skill_id) VALUES (?, 4)", candidateOf(application));
        jdbc.update("INSERT INTO match_score_requests (job_id, created_at) VALUES (?, ?)", Long.valueOf(id(job)),
                Timestamp.from(Instant.now().minus(Duration.ofMinutes(2))));
        calculate.executeLeftBehind();
        awaitScores(job, 100);
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM match_score_requests WHERE job_id = ?",
                Integer.class, Long.valueOf(id(job))));
    }

    @Test
    void alternativeNamesBelongToOneSkill() throws Exception {
        String admin = token(1, "ADMIN");
        String names = "/api/v1/skills/7/alternative-names";
        HttpResponse<String> saved = send("PUT", names, admin, "{\"names\":[\"ReactJS\",\"reactjs\",\" React \",\"\"]}");
        assertEquals(200, saved.statusCode(), saved.body());
        assertTrue(saved.body().contains("\"alternativeNames\":[\"ReactJS\"]"), saved.body());
        assertEquals(409, send("PUT", "/api/v1/skills/8/alternative-names", admin, "{\"names\":[\"REACTJS\"]}")
                .statusCode());
        assertEquals(409, send("PUT", names, admin, "{\"names\":[\"java\"]}").statusCode());
        assertEquals(409, send("POST", "/api/v1/skills", admin, "{\"name\":\"ReactJS\"}").statusCode());
        assertEquals(403, send("PUT", names, recruiter(), "{\"names\":[]}").statusCode());
        assertEquals(200, send("PUT", names, admin, "{\"names\":[]}").statusCode());
    }

    @Test
    void onlyAvailablePastCandidatesWithConsentAreSuggested() throws Exception {
        String recruiter = token(301, "RECRUITER");
        String earlier = job("[1]", "[]", null, recruiter);
        String best = past(earlier, "[1,2]", true, recruiter);
        String second = past(earlier, "[1]", true, recruiter);
        String noConsent = past(earlier, "[1,2]", false, recruiter);
        String noSkill = past(earlier, "[4]", true, recruiter);
        String hired = past(earlier, "[1,2]", true, recruiter);
        jdbc.update("UPDATE applications SET status = 'HIRED' WHERE id = ?", Long.valueOf(id(hired)));
        String elsewhere = past(job("[1]", "[]", null, token(302, "RECRUITER")), "[1,2]", true,
                token(302, "RECRUITER"));
        String email = email();
        String applied = apply(earlier, email, Map.of(POOL, "true"));
        String job = job("[1,2]", "[]", null, recruiter);
        apply(job, email, Map.of(POOL, "true"));

        HttpResponse<String> list = send("GET", job + "/past-candidates", recruiter, null);
        assertEquals(200, list.statusCode(), list.body());
        assertTrue(list.body().indexOf(candidate(best)) < list.body().indexOf(candidate(second)), list.body());
        assertTrue(list.body().contains(candidate(best)) && list.body().contains("\"score\":100"), list.body());
        for (String other : List.of(noConsent, noSkill, hired, elsewhere, applied)) {
            assertFalse(list.body().contains(candidate(other)), list.body());
        }

        // Inviting creates no application, and works once per job
        String invitations = job + "/past-candidates/invitations";
        assertEquals(201, send("POST", invitations, recruiter, ids(best)).statusCode());
        assertEquals(1, events.stream(JobInvitationSentEvent.class).count());
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM applications WHERE candidate_id = ?",
                Integer.class, candidateOf(best)));
        HttpResponse<String> again = send("POST", invitations, recruiter, ids(best));
        assertTrue(again.statusCode() == 409 && again.body().contains("MATCHING_R4"), again.body());
        assertEquals(409, send("POST", invitations, recruiter, ids(noConsent)).statusCode());
        assertEquals(400, send("POST", invitations, recruiter, "{\"candidateIds\":[]}").statusCode());
        assertEquals(403, send("POST", invitations, recruiter(), ids(second)).statusCode());

        // Another job within 30 days: a warning first
        String next = job("[1]", "[]", null, recruiter);
        assertTrue(send("GET", next + "/past-candidates", recruiter, null).body().contains("\"invitedElsewhereAt\":\"20"));
        HttpResponse<String> warned = send("POST", next + "/past-candidates/invitations", recruiter, ids(best));
        assertTrue(warned.statusCode() == 409 && warned.body().contains("MATCHING_R3"), warned.body());
        assertEquals(201, send("POST", next + "/past-candidates/invitations", recruiter,
                ids(best).replace("}", ",\"confirmed\":true}")).statusCode());

        // The email is only for those who still agree
        long invitation = events.stream(JobInvitationSentEvent.class).findFirst().orElseThrow().invitationId();
        String path = "/internal/job-invitations/" + invitation + "/email";
        assertEquals("Test Job", text(internal("GET", path), "jobTitle"));
        jdbc.update("UPDATE candidate_consents SET withdrawn_at = CURRENT_TIMESTAMP WHERE candidate_id = ?",
                candidateOf(best));
        assertEquals(204, internal("GET", path).statusCode());

        expect(send("POST", job + "/close", recruiter, null), "CLOSED");
        HttpResponse<String> closed = send("GET", job + "/past-candidates", recruiter, null);
        assertTrue(closed.statusCode() == 409 && closed.body().contains("MATCHING_R2"), closed.body());
    }

    private String past(String job, String skills, boolean consent, String recruiter) throws Exception {
        String application = apply(job, email(), Map.of(POOL, String.valueOf(consent)));
        profile(application, skills, null, recruiter);
        return application;
    }

    private void profile(String application, String skills, String years) throws Exception {
        profile(application, skills, years, recruiter());
    }

    /** Waits until the CV has been parsed, so that parsing does not add its skills afterwards. */
    private void profile(String application, String skills, String years, String recruiter) throws Exception {
        long candidate = candidateOf(application);
        for (int i = 0; i < 100 && jdbc.queryForObject("SELECT COUNT(*) FROM cvs WHERE candidate_id = ? AND "
                + "parse_status = 'PENDING'", Integer.class, candidate) > 0; i++) {
            Thread.sleep(100);
        }
        String email = jdbc.queryForObject("SELECT email FROM candidates WHERE id = ?", String.class, candidate);
        HttpResponse<String> saved = send("PUT", "/api/v1/candidates/" + candidate, recruiter,
                "{\"fullName\":\"Test Candidate\",\"email\":\"%s\",\"skillIds\":%s,\"experienceYears\":%s}"
                        .formatted(email, skills, years));
        assertEquals(200, saved.statusCode(), saved.body());
    }

    /** The scores in the order of the list, once the background run has them. */
    private HttpResponse<String> awaitScores(String job, int... expected) throws Exception {
        String wanted = java.util.Arrays.toString(expected);
        HttpResponse<String> list = null;
        for (int i = 0; i < 100; i++) {
            list = send("GET", job + "/ranked-applications", recruiter(), null);
            var matcher = java.util.regex.Pattern.compile("\"score\":(\\d+)").matcher(list.body());
            if (matcher.results().map(result -> result.group(1)).toList().toString().equals(wanted)) {
                return list;
            }
            Thread.sleep(100);
        }
        throw new AssertionError("expected " + wanted + " in " + list.body());
    }

    private String job(String skills, String preferred, Integer years, String recruiter) throws Exception {
        HttpResponse<String> created = send("POST", "/api/v1/jobs", recruiter, jobForm(skills, preferred, years, null));
        assertEquals(201, created.statusCode(), created.body());
        String job = "/api/v1/jobs/" + number(created, "id");
        expect(send("POST", job + "/publish", recruiter, null), "PUBLISHED");
        return job;
    }

    private void update(String job, String skills, String preferred, Integer years) throws Exception {
        int version = number(send("GET", job, recruiter(), null), "version");
        HttpResponse<String> saved = send("PUT", job, recruiter(), jobForm(skills, preferred, years, version));
        assertEquals(200, saved.statusCode(), saved.body());
    }

    private static String jobForm(String skills, String preferred, Integer years, Integer version) {
        return form(2, version).replace("\"skillIds\":[1]", "\"skillIds\":" + skills + ",\"preferredSkillIds\":"
                + preferred + ",\"minExperienceYears\":" + years);
    }

    private static int position(HttpResponse<String> list, String application) {
        return list.body().indexOf("\"applicationId\":" + id(application) + ",");
    }

    private String candidate(String application) {
        return "\"candidateId\":" + candidateOf(application) + ",";
    }

    private String ids(String application) {
        return "{\"candidateIds\":[" + candidateOf(application) + "]}";
    }

    private long candidateOf(String application) {
        return jdbc.queryForObject("SELECT candidate_id FROM applications WHERE id = ?", Long.class,
                Long.valueOf(id(application)));
    }
}
