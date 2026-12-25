package com.ats.offer.api.controller;

import com.ats.offer.api.request.OfferAnswerRequest;
import com.ats.offer.api.request.OfferDecisionRequest;
import com.ats.offer.application.response.OfferResponse;
import com.ats.offer.application.response.PublicOfferResponse;
import com.ats.offer.application.usecase.DecideOfferUseCase;
import com.ats.offer.application.usecase.RespondToOfferUseCase;
import com.ats.shared.web.ApiResponse;
import com.ats.shared.web.BaseController;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Links in emails: no login, the one-time token authorises. GET never changes anything, the answer is a separate
 * POST (BRULE-20).
 */
@RestController
@RequestMapping("/api/v1/public")
public class PublicOfferController extends BaseController {

    private final RespondToOfferUseCase respondToOffer;
    private final DecideOfferUseCase decideOffer;

    public PublicOfferController(RespondToOfferUseCase respondToOffer, DecideOfferUseCase decideOffer) {
        this.respondToOffer = respondToOffer;
        this.decideOffer = decideOffer;
    }

    /** UC-01.12. */
    @GetMapping("/offers/{token}")
    public ApiResponse<PublicOfferResponse> view(@PathVariable String token) {
        return ok(respondToOffer.view(token));
    }

    @PostMapping("/offers/{token}")
    public ApiResponse<PublicOfferResponse> answer(@PathVariable String token,
                                                   @Valid @RequestBody OfferAnswerRequest request) {
        return ok(respondToOffer.answer(token, request.accepted(), request.reason()));
    }

    /** UC-03.8, also for the HR director who has no account. */
    @GetMapping("/offer-approvals/{token}")
    public ApiResponse<OfferResponse> viewApproval(@PathVariable String token) {
        return ok(decideOffer.viewByLink(token));
    }

    @PostMapping("/offer-approvals/{token}")
    public ApiResponse<Void> decide(@PathVariable String token, @Valid @RequestBody OfferDecisionRequest request) {
        decideOffer.decideByLink(token, request.approve(), request.comment());
        return ok("Thank you, your decision has been recorded.", null);
    }
}
