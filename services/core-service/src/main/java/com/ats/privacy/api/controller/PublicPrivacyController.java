package com.ats.privacy.api.controller;

import com.ats.privacy.api.request.PersonalDataLinkRequest;
import com.ats.privacy.application.response.PersonalDataResponse;
import com.ats.privacy.application.usecase.ManagePersonalDataUseCase;
import com.ats.privacy.application.usecase.ManagePrivacySettingsUseCase;
import com.ats.privacy.domain.enums.RequestStatus;
import com.ats.privacy.domain.valueobject.PrivacyNotice;
import com.ats.shared.web.ApiResponse;
import com.ats.shared.web.BaseController;
import jakarta.validation.Valid;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** Career Site: the privacy notice, and UC-01.14 Manage Personal Data. */
@RestController
@RequestMapping("/api/v1/public")
public class PublicPrivacyController extends BaseController {

    private final ManagePersonalDataUseCase personalData;
    private final ManagePrivacySettingsUseCase settings;

    public PublicPrivacyController(ManagePersonalDataUseCase personalData, ManagePrivacySettingsUseCase settings) {
        this.personalData = personalData;
        this.settings = settings;
    }

    @GetMapping("/privacy-notice")
    public ApiResponse<PrivacyNotice> notice() {
        return ok(settings.currentNotice());
    }

    /** MSG-PRIV-001, whether or not the address is known. */
    @PostMapping("/personal-data/links")
    public ApiResponse<Void> requestLink(@Valid @RequestBody PersonalDataLinkRequest request) {
        personalData.requestLink(request.email());
        return ok("If this email address is in our system, you will receive a link shortly.", null);
    }

    @GetMapping("/personal-data/{token}")
    public ApiResponse<PersonalDataResponse> view(@PathVariable String token) {
        return ok(personalData.view(token));
    }

    @PostMapping("/personal-data/{token}/export")
    public ResponseEntity<byte[]> export(@PathVariable String token) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_TYPE, "application/zip")
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("personal-data.zip").build().toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(personalData.export(token));
    }

    @PostMapping("/personal-data/{token}/withdraw-talent-pool")
    public ApiResponse<Void> withdraw(@PathVariable String token) {
        personalData.withdrawTalentPool(token);
        return ok("We will not contact you about other jobs any more.", null);
    }

    @PostMapping("/personal-data/{token}/erase")
    public ApiResponse<Map<String, RequestStatus>> erase(@PathVariable String token) {
        RequestStatus status = personalData.erase(token);
        return ok(status == RequestStatus.WAITING_FOR_ADMIN
                ? "Your request has been passed to our administrators, who will contact you."
                : "Your request is in progress. You will receive an email when your data has been removed.",
                Map.of("status", status));
    }
}
