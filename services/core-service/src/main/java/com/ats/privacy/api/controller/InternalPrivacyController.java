package com.ats.privacy.api.controller;

import com.ats.privacy.application.contract.ErasureOrder;
import com.ats.privacy.application.contract.PrivacyAnswerEmail;
import com.ats.privacy.application.contract.PrivacyLinkEmail;
import com.ats.privacy.application.service.Erasures;
import com.ats.privacy.application.usecase.ManagePersonalDataUseCase;
import com.ats.privacy.application.usecase.ManagePrivacyRequestsUseCase;
import com.ats.privacy.domain.enums.ErasureService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** For notification-service and identity-service. */
@RestController
@RequestMapping("/internal")
public class InternalPrivacyController {

    private final ManagePersonalDataUseCase personalData;
    private final ManagePrivacyRequestsUseCase requests;
    private final Erasures erasures;

    public InternalPrivacyController(ManagePersonalDataUseCase personalData, ManagePrivacyRequestsUseCase requests,
                                     Erasures erasures) {
        this.personalData = personalData;
        this.requests = requests;
        this.erasures = erasures;
    }

    @PostMapping("/privacy-links/{id}/email")
    public PrivacyLinkEmail linkEmail(@PathVariable Long id) {
        return personalData.prepareEmail(id);
    }

    /** After CandidateErasureRequested: whose data to erase. */
    @GetMapping("/privacy-requests/{id}")
    public ErasureOrder order(@PathVariable Long id) {
        return requests.order(id);
    }

    /** CandidateErasureConfirmed. Confirming twice does no harm. */
    @PostMapping("/privacy-requests/{id}/confirmations/{service}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void confirm(@PathVariable Long id, @PathVariable ErasureService service) {
        if (service == ErasureService.CORE) {
            throw new IllegalArgumentException("core-service confirms its own part");
        }
        erasures.confirm(id, service);
    }

    /** After PrivacyRequestFinished; 204 when there is nothing to send. */
    @GetMapping("/privacy-requests/{id}/last-email")
    public ResponseEntity<PrivacyAnswerEmail> lastEmail(@PathVariable Long id) {
        return requests.lastEmail(id).map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PostMapping("/privacy-requests/{id}/last-email/sent")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void lastEmailSent(@PathVariable Long id) {
        requests.lastEmailSent(id);
    }
}
