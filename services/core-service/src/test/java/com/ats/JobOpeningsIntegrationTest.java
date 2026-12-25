package com.ats;

import com.ats.support.CoreApiTest;
import org.junit.jupiter.api.Test;

import java.net.http.HttpResponse;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** BRULE-18 and lost updates, over real HTTP: from the Career Site application to the accepted offer. */
class JobOpeningsIntegrationTest extends CoreApiTest {

    @Test
    void theLastHireClosesTheJobAndNoOneElseCanBeHired() throws Exception {
        String job = publishedJob(1);
        String first = offered(job, email());
        String second = offered(job, email());

        assertEquals(200, accept(first).statusCode());
        HttpResponse<String> filled = get(job);
        expect(filled, "CLOSED");
        assertEquals(1, number(filled, "hiredCount"));

        HttpResponse<String> refused = accept(second);
        assertEquals(409, refused.statusCode(), refused.body());
        assertTrue(refused.body().contains("JOB_R9"), refused.body());
        // Rolled back: the second candidate is still waiting, the recruiter decides
        expect(send("GET", second, recruiter(), null), "OFFERED");

        // Kanban drag & drop follows the same rule
        assertEquals(409, send("POST", second + "/move", recruiter(), "{\"toStatus\":\"HIRED\"}").statusCode());

        // One more opening: reopen, raise the number, publish, hire
        expect(send("POST", job + "/reopen", recruiter(), null), "DRAFT");
        assertEquals(409, send("POST", job + "/publish", recruiter(), null).statusCode());
        assertEquals(200, send("PUT", job, recruiter(), form(2, null)).statusCode());
        expect(send("POST", job + "/publish", recruiter(), null), "PUBLISHED");
        assertEquals(200, accept(second).statusCode());
        expect(get(job), "CLOSED");
    }

    @Test
    void openingsCannotBeReducedBelowTheHires() throws Exception {
        String job = publishedJob(3);
        assertEquals(200, accept(offered(job, email())).statusCode());
        assertEquals(200, accept(offered(job, email())).statusCode());
        expect(get(job), "PUBLISHED");

        HttpResponse<String> refused = send("PUT", job, recruiter(), form(1, null));
        assertEquals(409, refused.statusCode(), refused.body());
        assertTrue(refused.body().contains("JOB_R10"), refused.body());
        expect(send("PUT", job, recruiter(), form(2, null)), "CLOSED");
    }

    @Test
    void twoHiresForTheLastOpeningAtTheSameMoment() throws Exception {
        for (int round = 0; round < 5; round++) {
            String job = publishedJob(1);
            assertEquals(List.of(200, 409), together(offered(job, email()), offered(job, email())));
            assertEquals(1, number(get(job), "hiredCount"));
        }
    }

    @Test
    void twoHiresAtTheSameMomentBothSucceedWhenThereIsRoom() throws Exception {
        for (int round = 0; round < 5; round++) {
            String job = publishedJob(2);
            assertEquals(List.of(200, 200), together(offered(job, email()), offered(job, email())));
            assertEquals(2, number(get(job), "hiredCount"));
            expect(get(job), "CLOSED");
        }
    }

    @Test
    void acceptingTheSameOfferTwiceCountsOnce() throws Exception {
        for (int round = 0; round < 5; round++) {
            String job = publishedJob(3);
            String application = offered(job, email());
            assertEquals(List.of(200, 409), together(application, application));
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

    private List<Integer> together(String... applications) {
        List<CompletableFuture<Integer>> answers = java.util.Arrays.stream(applications)
                .map(application -> CompletableFuture.supplyAsync(() -> {
                    try {
                        return accept(application).statusCode();
                    } catch (Exception ex) {
                        throw new IllegalStateException(ex);
                    }
                })).toList();
        return answers.stream().map(CompletableFuture::join).sorted().toList();
    }

    private HttpResponse<String> accept(String application) throws Exception {
        return send("POST", application + "/offer-outcome", recruiter(), "{\"accepted\":true}");
    }

    private HttpResponse<String> get(String job) throws Exception {
        return send("GET", job, recruiter(), null);
    }
}
