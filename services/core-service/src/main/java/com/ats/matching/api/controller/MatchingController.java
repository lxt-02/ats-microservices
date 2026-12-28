package com.ats.matching.api.controller;

import com.ats.matching.api.request.InviteCandidatesRequest;
import com.ats.matching.api.request.ListRankedRequest;
import com.ats.matching.application.response.PastCandidateResponse;
import com.ats.matching.application.response.RankedApplicationResponse;
import com.ats.matching.application.usecase.InvitePastCandidatesUseCase;
import com.ats.matching.application.usecase.ListRankedApplicationsUseCase;
import com.ats.shared.security.CurrentUser;
import com.ats.shared.security.access.Permissions;
import com.ats.shared.security.access.RequiresPermission;
import com.ats.shared.web.ApiResponse;
import com.ats.shared.web.BaseController;
import com.ats.shared.web.PageResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/** UC-02.22 View Ranked Candidates and UC-02.23 Find Past Candidates for a Job. */
@RestController
@RequestMapping("/api/v1/jobs/{jobId}")
@RequiresPermission(Permissions.MATCHING_VIEW)
public class MatchingController extends BaseController {

    private final ListRankedApplicationsUseCase listRanked;
    private final InvitePastCandidatesUseCase pastCandidates;

    public MatchingController(ListRankedApplicationsUseCase listRanked, InvitePastCandidatesUseCase pastCandidates) {
        this.listRanked = listRanked;
        this.pastCandidates = pastCandidates;
    }

    @GetMapping("/ranked-applications")
    public ApiResponse<PageResponse<RankedApplicationResponse>> ranked(@PathVariable Long jobId,
                                                                       ListRankedRequest request, CurrentUser user) {
        return ok(listRanked.execute(jobId, request.pageOrDefault(), request.sizeOrDefault(), user));
    }

    @GetMapping("/past-candidates")
    public ApiResponse<List<PastCandidateResponse>> pastCandidates(@PathVariable Long jobId, CurrentUser user) {
        return ok(pastCandidates.suggest(jobId, user));
    }

    @PostMapping("/past-candidates/invitations")
    @RequiresPermission(Permissions.JOB_INVITATION_SEND)
    public ResponseEntity<ApiResponse<Map<String, Integer>>> invite(@PathVariable Long jobId,
                                                                    @Valid @RequestBody InviteCandidatesRequest request,
                                                                    CurrentUser user) {
        return created(Map.of("invited", pastCandidates.invite(jobId, request.candidateIds(),
                Boolean.TRUE.equals(request.confirmed()), user)));
    }
}
