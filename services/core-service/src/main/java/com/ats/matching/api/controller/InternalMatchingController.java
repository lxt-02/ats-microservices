package com.ats.matching.api.controller;

import com.ats.matching.application.contract.JobInvitationEmail;
import com.ats.matching.application.usecase.InvitePastCandidatesUseCase;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** For notification-service, after JobInvitationSent; 204 when there is nothing to send any more. */
@RestController
@RequestMapping("/internal/job-invitations")
public class InternalMatchingController {

    private final InvitePastCandidatesUseCase pastCandidates;

    public InternalMatchingController(InvitePastCandidatesUseCase pastCandidates) {
        this.pastCandidates = pastCandidates;
    }

    @GetMapping("/{id}/email")
    public ResponseEntity<JobInvitationEmail> email(@PathVariable Long id) {
        return pastCandidates.prepareEmail(id).map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }
}
