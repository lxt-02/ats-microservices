package com.ats.offer.api.controller;

import com.ats.offer.api.request.ApprovalPreviewRequest;
import com.ats.offer.api.request.OfferDecisionRequest;
import com.ats.offer.api.request.OfferTermsRequest;
import com.ats.offer.api.request.WithdrawOfferRequest;
import com.ats.offer.application.response.OfferFormResponse;
import com.ats.offer.application.response.OfferResponse;
import com.ats.offer.application.usecase.DecideOfferUseCase;
import com.ats.offer.application.usecase.DraftOfferUseCase;
import com.ats.offer.application.usecase.ManageOfferUseCase;
import com.ats.offer.application.usecase.QueryOffersUseCase;
import com.ats.offer.domain.valueobject.RequiredApproval;
import com.ats.shared.security.CurrentUser;
import com.ats.shared.security.access.Permissions;
import com.ats.shared.security.access.RequiresPermission;
import com.ats.shared.web.ApiResponse;
import com.ats.shared.web.BaseController;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Offers (UC-02.19, UC-02.20) and their approval in the portal (UC-03.8). */
@RestController
@RequestMapping("/api/v1")
@RequiresPermission(Permissions.OFFER_MANAGE)
public class OfferController extends BaseController {

    private final DraftOfferUseCase draftOffer;
    private final ManageOfferUseCase manageOffer;
    private final DecideOfferUseCase decideOffer;
    private final QueryOffersUseCase queryOffers;

    public OfferController(DraftOfferUseCase draftOffer, ManageOfferUseCase manageOffer,
                           DecideOfferUseCase decideOffer, QueryOffersUseCase queryOffers) {
        this.draftOffer = draftOffer;
        this.manageOffer = manageOffer;
        this.decideOffer = decideOffer;
        this.queryOffers = queryOffers;
    }

    @GetMapping("/applications/{applicationId}/offers")
    @RequiresPermission(Permissions.OFFER_VIEW)
    public ApiResponse<List<OfferResponse>> versions(@PathVariable Long applicationId, CurrentUser user) {
        return ok(queryOffers.ofApplication(applicationId, user));
    }

    /** Start values of a new offer. */
    @GetMapping("/applications/{applicationId}/offers/form")
    public ApiResponse<OfferFormResponse> form(@PathVariable Long applicationId, CurrentUser user) {
        return ok(draftOffer.form(applicationId, user));
    }

    /** Which levels this salary needs, and why. */
    @PostMapping("/applications/{applicationId}/offers/required-approvals")
    public ApiResponse<List<RequiredApproval>> requiredApprovals(@PathVariable Long applicationId,
                                                                 @Valid @RequestBody ApprovalPreviewRequest request,
                                                                 CurrentUser user) {
        return ok(draftOffer.requiredApprovals(applicationId, request.baseSalary(), request.currency(), user));
    }

    @PostMapping("/applications/{applicationId}/offers")
    public ResponseEntity<ApiResponse<OfferResponse>> create(@PathVariable Long applicationId,
                                                             @RequestBody OfferTermsRequest request,
                                                             CurrentUser user) {
        return created(draftOffer.create(applicationId, request.toTerms(), user));
    }

    @GetMapping("/offers/{id}")
    @RequiresPermission(Permissions.OFFER_VIEW)
    public ApiResponse<OfferResponse> get(@PathVariable Long id, CurrentUser user) {
        return ok(queryOffers.get(id, user));
    }

    @PutMapping("/offers/{id}")
    public ApiResponse<OfferResponse> edit(@PathVariable Long id, @RequestBody OfferTermsRequest request,
                                           CurrentUser user) {
        return ok(draftOffer.edit(id, request.toTerms(), request.version(), user));
    }

    @PostMapping("/offers/{id}/submit")
    public ApiResponse<OfferResponse> submit(@PathVariable Long id, CurrentUser user) {
        OfferResponse offer = manageOffer.submit(id, user);
        List<String> approvers = offer.approvals().stream()
                .filter(step -> step.decidedAt() == null)
                .map(OfferResponse.Approval::approver).toList();
        return ok("Offer has been submitted for approval. Approvers: " + String.join(", ", approvers) + ".", offer);
    }

    @PostMapping("/offers/{id}/send")
    public ApiResponse<OfferResponse> send(@PathVariable Long id, CurrentUser user) {
        return ok(manageOffer.send(id, user));
    }

    @PostMapping("/offers/{id}/revise")
    public ApiResponse<OfferResponse> revise(@PathVariable Long id, CurrentUser user) {
        return ok(manageOffer.revise(id, user));
    }

    @PostMapping("/offers/{id}/withdraw")
    public ApiResponse<OfferResponse> withdraw(@PathVariable Long id,
                                               @Valid @RequestBody(required = false) WithdrawOfferRequest request,
                                               CurrentUser user) {
        return ok(request == null ? manageOffer.withdraw(id, null, false, user)
                : manageOffer.withdraw(id, request.reason(), request.closeApplication(), user));
    }

    @GetMapping("/offers/pending-approvals")
    @RequiresPermission(Permissions.OFFER_APPROVE)
    public ApiResponse<List<OfferResponse>> pendingApprovals(CurrentUser user) {
        return ok(queryOffers.waitingFor(user));
    }

    @PostMapping("/offers/{id}/decision")
    @RequiresPermission(Permissions.OFFER_APPROVE)
    public ApiResponse<OfferResponse> decide(@PathVariable Long id, @Valid @RequestBody OfferDecisionRequest request,
                                             CurrentUser user) {
        return ok(decideOffer.decide(id, request.approve(), request.comment(), user));
    }
}
