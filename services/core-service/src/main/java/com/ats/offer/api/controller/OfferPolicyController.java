package com.ats.offer.api.controller;

import com.ats.offer.api.request.OfferPolicyRequest;
import com.ats.offer.application.usecase.ManageOfferPolicyUseCase;
import com.ats.offer.domain.aggregate.OfferPolicy;
import com.ats.shared.security.CurrentUser;
import com.ats.shared.security.access.Permissions;
import com.ats.shared.security.access.RequiresPermission;
import com.ats.shared.web.ApiResponse;
import com.ats.shared.web.BaseController;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** UC-04.7 Configure Offer Approval Policy. */
@RestController
@RequestMapping("/api/v1/offer-policy")
@RequiresPermission(Permissions.OFFER_POLICY_MANAGE)
public class OfferPolicyController extends BaseController {

    private final ManageOfferPolicyUseCase useCase;

    public OfferPolicyController(ManageOfferPolicyUseCase useCase) {
        this.useCase = useCase;
    }

    @GetMapping
    public ApiResponse<OfferPolicy> get() {
        return ok(useCase.get());
    }

    @PutMapping
    public ApiResponse<OfferPolicy> save(@RequestBody OfferPolicyRequest request, CurrentUser user) {
        return ok(useCase.save(request.toPolicy(), user.actor()));
    }
}
