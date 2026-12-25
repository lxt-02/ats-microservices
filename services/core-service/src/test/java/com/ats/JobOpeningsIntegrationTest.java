package com.ats;

import com.ats.support.CoreApiTest;
import org.junit.jupiter.api.Test;

import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** BRULE-18 and lost updates, over real HTTP: from the Career Site application to the accepted offer. */
class JobOpeningsIntegrationTest extends CoreApiTest {

    @Test
    void aSentOfferReservesAnOpeningAndTheLastHireClosesTheJob() throws Exception {
        String job = publishedJob(1);
        String first = offered(job, email());
        String second = offered(job, email());
        String secondOffer = approvedOffer(second);
        String firstOffer = sentOffer(first);
        assertEquals(1, number(get(job), "reservedCount"));

        HttpResponse<String> refused = send("POST", secondOffer + "/send", recruiter(), null);
        assertEquals(409, refused.statusCode(), refused.body());
        assertTrue(refused.body().contains("JOB_R9"), refused.body());
        // Rolled back: still approved, and it can be sent once the opening is free again
        expect(send("GET", secondOffer, recruiter(), null), "APPROVED");
        expect(send("POST", firstOffer + "/withdraw", recruiter(), null), "WITHDRAWN");
        assertEquals(0, number(get(job), "reservedCount"));
        expect(send("POST", secondOffer + "/send", recruiter(), null), "SENT");

        assertEquals(200, accept(second).statusCode());
        HttpResponse<String> filled = get(job);
        expect(filled, "CLOSED");
        assertEquals(1, number(filled, "hiredCount"));
        assertEquals(0, number(filled, "reservedCount"));

        // One more opening: reopen, raise the number, publish, hire
        String revised = "/api/v1/offers/" + number(send("POST", firstOffer + "/revise", recruiter(), null), "id");
        expect(send("POST", revised + "/submit", recruiter(), null), "PENDING_APPROVAL");
        expect(send("POST", revised + "/decision", manager(), "{\"decision\":\"APPROVE\"}"), "APPROVED");
        assertEquals(409, send("POST", revised + "/send", recruiter(), null).statusCode());
        expect(send("POST", job + "/reopen", recruiter(), null), "DRAFT");
        assertEquals(409, send("POST", job + "/publish", recruiter(), null).statusCode());
        assertEquals(200, send("PUT", job, recruiter(), form(2, null)).statusCode());
        expect(send("POST", job + "/publish", recruiter(), null), "PUBLISHED");
        expect(send("POST", revised + "/send", recruiter(), null), "SENT");
        assertEquals(200, accept(first).statusCode());
        expect(get(job), "CLOSED");
    }

    @Test
    void openingsCannotBeReducedBelowTheHiresAndSentOffers() throws Exception {
        String job = publishedJob(3);
        String hired = offered(job, email());
        sentOffer(hired);
        assertEquals(200, accept(hired).statusCode());
        String waiting = offered(job, email());
        sentOffer(waiting);
        expect(get(job), "PUBLISHED");

        HttpResponse<String> refused = send("PUT", job, recruiter(), form(1, null));
        assertEquals(409, refused.statusCode(), refused.body());
        assertTrue(refused.body().contains("JOB_R10"), refused.body());
        expect(send("PUT", job, recruiter(), form(2, null)), "PUBLISHED");
        assertEquals(200, accept(waiting).statusCode());
        expect(get(job), "CLOSED");
    }

    /** NFR-SAFE-04. */
    @Test
    void manyOffersSentAtTheSameMomentForTheLastOpening() throws Exception {
        String job = publishedJob(1);
        List<Callable<HttpResponse<String>>> requests = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            String offer = approvedOffer(offered(job, email()));
            requests.add(() -> send("POST", offer + "/send", recruiter(), null));
        }
        List<Integer> codes = together(requests);
        assertEquals(200, codes.get(0), codes.toString());
        assertEquals(19, Collections.frequency(codes, 409), codes.toString());
        assertEquals(1, number(get(job), "reservedCount"));
    }

    @Test
    void twoHiresAtTheSameMomentBothSucceedWhenThereIsRoom() throws Exception {
        for (int round = 0; round < 5; round++) {
            String job = publishedJob(2);
            String first = offered(job, email());
            String second = offered(job, email());
            sentOffer(first);
            sentOffer(second);
            assertEquals(List.of(200, 200), together(List.of(() -> accept(first), () -> accept(second))));
            assertEquals(2, number(get(job), "hiredCount"));
            expect(get(job), "CLOSED");
        }
    }

    @Test
    void acceptingTheSameOfferTwiceCountsOnce() throws Exception {
        for (int round = 0; round < 5; round++) {
            String job = publishedJob(3);
            String application = offered(job, email());
            sentOffer(application);
            assertEquals(List.of(200, 409),
                    together(List.of(() -> accept(application), () -> accept(application))));
            assertEquals(1, number(get(job), "hiredCount"));
        }
    }

    @Test
    void anEditBasedOnAnOldCopyIsRefused() throws Exception {
        String job = publishedJob(2);
        int version = number(get(job), "version");

        HttpResponse<String> first = send("PUT", job, recruiter(), form(3, version));
        assertEquals(200, first.statusCode(), first.body());
        assertEquals(version + 1, number(first, "version"));

        HttpResponse<String> second = send("PUT", job, recruiter(), form(4, version));
        assertEquals(409, second.statusCode(), second.body());
        assertEquals(3, number(get(job), "positionsCount"));
    }

    private HttpResponse<String> accept(String application) throws Exception {
        return send("POST", application + "/offer-outcome", recruiter(), "{\"accepted\":true}");
    }

    private HttpResponse<String> get(String job) throws Exception {
        return send("GET", job, recruiter(), null);
    }
}
