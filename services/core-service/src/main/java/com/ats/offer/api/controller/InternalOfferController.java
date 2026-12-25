package com.ats.offer.api.controller;

import com.ats.offer.application.contract.OfferEmail;
import com.ats.offer.application.usecase.PrepareOfferEmailUseCase;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Service-to-service API for notification-service; guarded by the internal token, not by user JWTs. */
@RestController
@RequestMapping("/internal/offers")
public class InternalOfferController {

    private final PrepareOfferEmailUseCase prepareEmail;

    public InternalOfferController(PrepareOfferEmailUseCase prepareEmail) {
        this.prepareEmail = prepareEmail;
    }

    /** After OfferSent. Every call creates a new link. */
    @PostMapping("/{id}/candidate-email")
    public OfferEmail candidateEmail(@PathVariable Long id) {
        return prepareEmail.forCandidate(id);
    }

    /** After OfferApprovalRequested. */
    @PostMapping("/{id}/approvals/{approvalId}/email")
    public OfferEmail approvalEmail(@PathVariable Long id, @PathVariable Long approvalId) {
        return prepareEmail.forApprover(id, approvalId);
    }
}
