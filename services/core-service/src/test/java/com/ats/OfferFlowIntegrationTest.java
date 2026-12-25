package com.ats;

import com.ats.offer.application.usecase.FollowUpOffersUseCase;
import com.ats.support.CoreApiTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.net.http.HttpResponse;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** UC-02.19, UC-02.20, UC-03.8, UC-01.12 and UC-04.7 over real HTTP. */
class OfferFlowIntegrationTest extends CoreApiTest {

    @Autowired
    private FollowUpOffersUseCase followUp;
    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void theCandidateAcceptsThroughTheLink() throws Exception {
        String job = publishedJob(1);
        String application = offered(job, email());
        HttpResponse<String> form = send("GET", application + "/offers/form", recruiter(), null);
        assertTrue(form.body().contains("\"name\":\"Engineering\"") && form.body().contains("\"currency\":\"VND\""),
                form.body());

        String offer = sentOffer(application);
        HttpResponse<String> email = internal("/internal/offers/" + id(offer) + "/candidate-email");
        assertFalse(email.body().contains("Strong candidate"), email.body());
        String link = "/api/v1/public/offers/" + text(email, "linkToken");

        HttpResponse<String> page = send("GET", link, null, null);
        assertEquals(200, page.statusCode(), page.body());
        assertTrue(page.body().contains("Welcome") && page.body().contains("40000000"), page.body());
        assertFalse(page.body().contains("Strong candidate"), page.body());
        // Opening the link changed nothing
        expect(send("GET", offer, recruiter(), null), "SENT");

        assertEquals("ACCEPTED", text(send("POST", link, null, "{\"accepted\":true}"), "answer"));
        expect(send("GET", offer, recruiter(), null), "ACCEPTED");
        expect(send("GET", application, recruiter(), null), "HIRED");
        expect(send("GET", job, recruiter(), null), "CLOSED");
        // The first answer stands
        assertEquals("ACCEPTED", text(send("POST", link, null, "{\"accepted\":false}"), "answer"));
        assertEquals("ACCEPTED", text(send("GET", link, null, null), "answer"));
    }

    @Test
    void theCandidateDeclinesAndTheOpeningIsFreeAgain() throws Exception {
        String job = publishedJob(1);
        String application = offered(job, email());
        String offer = sentOffer(application);
        String link = candidateLink(offer);

        assertEquals("DECLINED",
                text(send("POST", link, null, "{\"accepted\":false,\"reason\":\"Too far\"}"), "answer"));
        expect(send("GET", application, recruiter(), null), "OFFER_DECLINED");
        assertEquals("Too far", text(send("GET", offer, recruiter(), null), "closeReason"));
        assertEquals(0, number(send("GET", job, recruiter(), null), "reservedCount"));
    }

    @Test
    void anOverBudgetOfferNeedsTheHrDirector() throws Exception {
        String application = offered(publishedJob(1), email());
        savePolicy();
        String preview = send("POST", application + "/offers/required-approvals", recruiter(),
                "{\"baseSalary\":50000001,\"currency\":\"VND\"}").body();
        assertTrue(preview.contains("HR_DIRECTOR") && preview.contains("above the job maximum"), preview);
        assertFalse(send("POST", application + "/offers/required-approvals", recruiter(),
                "{\"baseSalary\":50000000,\"currency\":\"VND\"}").body().contains("HR_DIRECTOR"));

        String offer = draftOffer(application, 60_000_000);
        HttpResponse<String> submitted = send("POST", offer + "/submit", recruiter(), null);
        expect(submitted, "PENDING_APPROVAL");
        assertTrue(submitted.body().contains("Approvers: Test Manager, HR Director."), submitted.body());
        assertTrue(send("GET", "/api/v1/offers/pending-approvals", manager(), null).body()
                .contains("\"id\":" + id(offer) + ","));

        // Level 2 is not asked before level 1 has approved
        assertEquals(409, internal(approvalEmail(offer, 2)).statusCode());
        String managerLink = approvalLink(offer, 1);
        expect(send("POST", offer + "/decision", manager(), "{\"decision\":\"APPROVE\"}"), "PENDING_APPROVAL");
        // The hiring manager cannot decide for the HR director, not even with the old link
        assertEquals(409, send("POST", offer + "/decision", manager(), "{\"decision\":\"APPROVE\"}").statusCode());
        assertEquals(409, send("POST", managerLink, null, "{\"decision\":\"APPROVE\"}").statusCode());

        HttpResponse<String> email = internal(approvalEmail(offer, 2));
        assertEquals("hr@example.com", text(email, "recipientEmail"));
        String link = "/api/v1/public/offer-approvals/" + text(email, "linkToken");
        // An approval link is not a candidate link, and the other way round
        assertEquals(409, send("GET", link.replace("offer-approvals", "offers"), null, null).statusCode());
        assertTrue(send("GET", link, null, null).body().contains("Strong candidate"));
        assertEquals(400, send("POST", link, null, "{\"decision\":\"REJECT\"}").statusCode());
        assertEquals(200, send("POST", link, null, "{\"decision\":\"APPROVE\"}").statusCode());
        expect(send("GET", offer, recruiter(), null), "APPROVED");
        assertEquals(409, send("GET", link, null, null).statusCode());
    }

    @Test
    void aRejectedOfferGoesBackToTheDraftAndIsApprovedAgain() throws Exception {
        String offer = draftOffer(offered(publishedJob(1), email()), 45_000_000);
        expect(send("POST", offer + "/submit", recruiter(), null), "PENDING_APPROVAL");
        String oldLink = approvalLink(offer, 1);
        // Read-only while it waits
        assertEquals(409, send("PUT", offer, recruiter(), terms(1)).statusCode());
        assertEquals(409, send("POST", offer + "/withdraw", recruiter(), null).statusCode());

        assertEquals(400, send("POST", offer + "/decision", manager(), "{\"decision\":\"REJECT\"}").statusCode());
        HttpResponse<String> rejected = send("POST", offer + "/decision", manager(),
                "{\"decision\":\"REJECT\",\"comment\":\"Too high\"}");
        expect(rejected, "DRAFT");
        assertEquals("Too high", text(rejected, "comment"));

        assertEquals(200, send("PUT", offer, recruiter(), terms(35_000_000)).statusCode());
        expect(send("POST", offer + "/submit", recruiter(), null), "PENDING_APPROVAL");
        // The link of the first submission does not decide the second one
        assertEquals(409, send("POST", oldLink, null, "{\"decision\":\"APPROVE\"}").statusCode());
        expect(send("POST", offer + "/decision", manager(), "{\"decision\":\"APPROVE\"}"), "APPROVED");
    }

    @Test
    void aDraftMayBeIncompleteButASubmissionMayNot() throws Exception {
        String application = offered(publishedJob(1), email());
        HttpResponse<String> created = send("POST", application + "/offers", recruiter(), "{\"currency\":\"VND\"}");
        assertEquals(201, created.statusCode(), created.body());
        String offer = "/api/v1/offers/" + number(created, "id");

        HttpResponse<String> incomplete = send("POST", offer + "/submit", recruiter(), null);
        assertEquals(400, incomplete.statusCode(), incomplete.body());
        assertTrue(incomplete.body().contains("baseSalary") && incomplete.body().contains("startDate"));
        assertEquals(400, send("PUT", offer, recruiter(), "{\"baseSalary\":-1}").statusCode());
        assertEquals(400, send("PUT", offer, recruiter(), "{\"validityDays\":15}").statusCode());

        // The candidate must be able to answer before the first day
        String early = terms(1).replace(LocalDate.now().plusDays(30).toString(), LocalDate.now().plusDays(4).toString());
        assertEquals(200, send("PUT", offer, recruiter(), early).statusCode());
        HttpResponse<String> refused = send("POST", offer + "/submit", recruiter(), null);
        assertTrue(refused.body().contains("OFFER_R9"), refused.body());

        // Only one open offer, and an edit of an old copy is refused
        assertEquals(409, send("POST", application + "/offers", recruiter(), terms(1)).statusCode());
        assertEquals(409, send("PUT", offer, recruiter(), "{\"version\":0}").statusCode());
    }

    @Test
    void offersAreForCandidatesInTheOfferedStage() throws Exception {
        String application = apply(publishedJob(1), email());
        HttpResponse<String> refused = send("POST", application + "/offers", recruiter(), terms(1));
        assertEquals(409, refused.statusCode(), refused.body());
        assertTrue(refused.body().contains("OFFER_R4"), refused.body());
    }

    @Test
    void twoOffersForOneCandidateAtTheSameMoment() throws Exception {
        for (int round = 0; round < 5; round++) {
            String application = offered(publishedJob(1), email());
            assertEquals(List.of(201, 409), together(List.of(
                    () -> send("POST", application + "/offers", recruiter(), terms(1)),
                    () -> send("POST", application + "/offers", recruiter(), terms(2)))));
        }
    }

    @Test
    void revisingWithdrawsTheSentOfferAndNeedsANewApproval() throws Exception {
        String job = publishedJob(1);
        String application = offered(job, email());
        String offer = sentOffer(application);
        String link = candidateLink(offer);

        HttpResponse<String> revised = send("POST", offer + "/revise", recruiter(), null);
        expect(revised, "DRAFT");
        assertEquals(2, number(revised, "versionNo"));
        assertTrue(revised.body().contains("40000000"), revised.body());
        expect(send("GET", offer, recruiter(), null), "WITHDRAWN");
        assertEquals(0, number(send("GET", job, recruiter(), null), "reservedCount"));

        HttpResponse<String> old = send("POST", link, null, "{\"accepted\":true}");
        assertEquals(409, old.statusCode(), old.body());
        assertTrue(old.body().contains("This offer is no longer available"), old.body());
        assertEquals(409, send("POST", "/api/v1/offers/" + number(revised, "id") + "/send", recruiter(), null)
                .statusCode());
        String versions = send("GET", application + "/offers", recruiter(), null).body();
        assertTrue(versions.indexOf("\"versionNo\":2") < versions.indexOf("\"versionNo\":1"), versions);
        // Version 1 is history now
        assertEquals(409, send("POST", offer + "/revise", recruiter(), null).statusCode());
    }

    @Test
    void withdrawingCanCloseTheApplication() throws Exception {
        String job = publishedJob(1);
        String application = offered(job, email());
        String offer = sentOffer(application);
        // Not from the Kanban board: the offer has to end as well
        HttpResponse<String> dragged = send("POST", application + "/move", recruiter(), "{\"toStatus\":\"REJECTED\"}");
        assertEquals(409, dragged.statusCode(), dragged.body());
        assertTrue(dragged.body().contains("APPLICATION_R12"), dragged.body());

        assertEquals(400, send("POST", offer + "/withdraw", recruiter(), "{\"closeApplication\":true}").statusCode());
        expect(send("POST", offer + "/withdraw", recruiter(),
                "{\"closeApplication\":true,\"reason\":\"Position cancelled\"}"), "WITHDRAWN");
        expect(send("GET", application, recruiter(), null), "REJECTED");
        assertEquals(0, number(send("GET", job, recruiter(), null), "reservedCount"));
        expect(send("POST", application + "/reopen", recruiter(), "{}"), "OFFERED");
    }

    @Test
    void theRecruiterRecordsTheAnswer() throws Exception {
        String application = offered(publishedJob(1), email());
        assertRefused(application);
        String offer = approvedOffer(application);
        assertRefused(application);
        // Declined before it was sent: the offer ends with the application
        expect(send("POST", application + "/move", recruiter(), "{\"toStatus\":\"OFFER_DECLINED\"}"),
                "OFFER_DECLINED");
        expect(send("GET", offer, recruiter(), null), "WITHDRAWN");
    }

    @Test
    void anExpiredOfferCannotBeAcceptedButTheApplicationStaysOffered() throws Exception {
        String job = publishedJob(1);
        String application = offered(job, email());
        String offer = sentOffer(application);
        String link = candidateLink(offer);
        followUp.expireOffers();
        expect(send("GET", offer, recruiter(), null), "SENT");

        expireNow(offer);
        // Also before the job has run
        assertEquals(409, send("POST", link, null, "{\"accepted\":true}").statusCode());
        assertRefused(application);
        followUp.expireOffers();
        expect(send("GET", offer, recruiter(), null), "EXPIRED");
        expect(send("GET", application, recruiter(), null), "OFFERED");
        assertEquals(0, number(send("GET", job, recruiter(), null), "reservedCount"));

        expect(send("POST", offer + "/revise", recruiter(), null), "DRAFT");
        expect(send("GET", offer, recruiter(), null), "EXPIRED");
    }

    /** NFR-SAFE-04: whatever happens at the same moment, the offer has one outcome and the counters fit it. */
    @Test
    void acceptAndWithdrawAtTheSameMoment() throws Exception {
        for (int round = 0; round < 8; round++) {
            String job = publishedJob(1);
            String application = offered(job, email());
            String offer = sentOffer(application);
            String link = candidateLink(offer);
            assertEquals(List.of(200, 409), together(List.of(
                    () -> send("POST", link, null, "{\"accepted\":true}"),
                    () -> send("POST", offer + "/withdraw", recruiter(), null))));

            boolean accepted = send("GET", offer, recruiter(), null).body().contains("\"status\":\"ACCEPTED\"");
            expect(send("GET", application, recruiter(), null), accepted ? "HIRED" : "OFFERED");
            HttpResponse<String> after = send("GET", job, recruiter(), null);
            assertEquals(accepted ? 1 : 0, number(after, "hiredCount"));
            assertEquals(0, number(after, "reservedCount"));
        }
    }

    @Test
    void theApproverIsRemindedOnceAfterTwoBusinessDays() throws Exception {
        String offer = draftOffer(offered(publishedJob(1), email()), 40_000_000);
        expect(send("POST", offer + "/submit", recruiter(), null), "PENDING_APPROVAL");
        followUp.remindApprovers();
        assertEquals(0, reminded(offer));

        // 5 days always contain 2 business days
        jdbc.update("UPDATE offer_approvals SET requested_at = ? WHERE offer_id = ?",
                Timestamp.from(Instant.now().minus(5, ChronoUnit.DAYS)), Long.valueOf(id(offer)));
        followUp.remindApprovers();
        assertEquals(1, reminded(offer));
        int version = number(send("GET", offer, recruiter(), null), "version");
        followUp.remindApprovers();
        assertEquals(version, number(send("GET", offer, recruiter(), null), "version"));
    }

    /** NFR-SEC-10. */
    @Test
    void onlyTheRecruiterAndTheApproversSeeTheSalary() throws Exception {
        String application = offered(publishedJob(1), email());
        String offer = draftOffer(application, 40_000_000);
        // Not an approver yet
        assertEquals(403, send("GET", offer, manager(), null).statusCode());
        expect(send("POST", offer + "/submit", recruiter(), null), "PENDING_APPROVAL");
        assertEquals(200, send("GET", offer, manager(), null).statusCode());
        assertEquals(200, send("GET", application + "/offers", manager(), null).statusCode());

        for (String other : List.of(token(1, "ADMIN"), token(99, "RECRUITER"), token(98, "HIRING_MANAGER"))) {
            assertEquals(403, send("GET", offer, other, null).statusCode());
            assertEquals(403, send("GET", application + "/offers", other, null).statusCode());
            assertEquals(403, send("POST", offer + "/decision", other, "{\"decision\":\"APPROVE\"}").statusCode());
            assertEquals(403, send("POST", offer + "/send", other, null).statusCode());
        }
        assertEquals(401, send("GET", offer, null, null).statusCode());
        assertEquals(401, send("POST", "/internal/offers/" + id(offer) + "/candidate-email", null, null).statusCode());
        assertEquals(409, send("GET", "/api/v1/public/offers/unknown-token", null, null).statusCode());
    }

    @Test
    void thePolicyIsForAdminsAndItsChangesAreKept() throws Exception {
        savePolicy();
        assertEquals(403, send("GET", "/api/v1/offer-policy", recruiter(), null).statusCode());
        String admin = token(1, "ADMIN");
        assertEquals(400, send("PUT", "/api/v1/offer-policy", admin, "{\"defaultValidityDays\":5}").statusCode());
        assertEquals(400, send("PUT", "/api/v1/offer-policy", admin,
                "{\"hrDirectorEmail\":\"hr@example.com\",\"defaultValidityDays\":15}").statusCode());
        HttpResponse<String> policy = send("GET", "/api/v1/offer-policy", admin, null);
        assertEquals("hr@example.com", text(policy, "hrDirectorEmail"));
        assertTrue(policy.body().contains("\"VND\":30000000"), policy.body());
        assertNotEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM offer_policy_changes", Integer.class));
    }

    private void savePolicy() throws Exception {
        assertEquals(200, send("PUT", "/api/v1/offer-policy", token(1, "ADMIN"),
                "{\"hrDirectorEmail\":\"hr@example.com\",\"defaultValidityDays\":5,\"limits\":{\"VND\":30000000}}")
                .statusCode());
    }

    private void assertRefused(String application) throws Exception {
        HttpResponse<String> refused = send("POST", application + "/offer-outcome", recruiter(), "{\"accepted\":true}");
        assertEquals(409, refused.statusCode(), refused.body());
        assertTrue(refused.body().contains("OFFER_R10"), refused.body());
        expect(send("GET", application, recruiter(), null), "OFFERED");
    }

    private String candidateLink(String offer) throws Exception {
        return "/api/v1/public/offers/" + text(internal("/internal/offers/" + id(offer) + "/candidate-email"),
                "linkToken");
    }

    private String approvalLink(String offer, int level) throws Exception {
        return "/api/v1/public/offer-approvals/" + text(internal(approvalEmail(offer, level)), "linkToken");
    }

    private String approvalEmail(String offer, int level) {
        Long approval = jdbc.queryForObject("SELECT MAX(id) FROM offer_approvals WHERE offer_id = ? "
                + "AND approval_level = ?", Long.class, Long.valueOf(id(offer)), level);
        return "/internal/offers/" + id(offer) + "/approvals/" + approval + "/email";
    }

    private void expireNow(String offer) {
        jdbc.update("UPDATE offers SET expires_at = ? WHERE id = ?",
                Timestamp.from(Instant.now().minusSeconds(1)), Long.valueOf(id(offer)));
    }

    private Integer reminded(String offer) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM offer_approvals WHERE offer_id = ? "
                + "AND reminded_at IS NOT NULL", Integer.class, Long.valueOf(id(offer)));
    }
}
