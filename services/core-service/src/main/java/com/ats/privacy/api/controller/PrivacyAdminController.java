package com.ats.privacy.api.controller;

import com.ats.privacy.api.request.ListPrivacyRequest;
import com.ats.privacy.api.request.PrivacySettingsRequest;
import com.ats.privacy.api.request.PublishNoticeRequest;
import com.ats.privacy.api.request.RefuseRequest;
import com.ats.privacy.application.response.PrivacyRequestResponse;
import com.ats.privacy.application.usecase.ManagePrivacyRequestsUseCase;
import com.ats.privacy.application.usecase.ManagePrivacySettingsUseCase;
import com.ats.privacy.domain.valueobject.PrivacyNotice;
import com.ats.privacy.domain.valueobject.PrivacySettings;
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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** UC-04.9 Manage Data Retention and Requests. */
@RestController
@RequestMapping("/api/v1/privacy")
@RequiresPermission(Permissions.PRIVACY_MANAGE)
public class PrivacyAdminController extends BaseController {

    private final ManagePrivacyRequestsUseCase requests;
    private final ManagePrivacySettingsUseCase settings;

    public PrivacyAdminController(ManagePrivacyRequestsUseCase requests, ManagePrivacySettingsUseCase settings) {
        this.requests = requests;
        this.settings = settings;
    }

    @GetMapping("/requests")
    public ApiResponse<PageResponse<PrivacyRequestResponse>> list(ListPrivacyRequest request) {
        return ok(requests.list(Boolean.TRUE.equals(request.all()), request.pageOrDefault(),
                request.sizeOrDefault()));
    }

    @PostMapping("/requests/{id}/retry")
    public ApiResponse<PrivacyRequestResponse> retry(@PathVariable Long id) {
        return ok(requests.retry(id));
    }

    @PostMapping("/requests/{id}/close")
    public ApiResponse<PrivacyRequestResponse> close(@PathVariable Long id, CurrentUser user) {
        return ok(requests.close(id, user.actor()));
    }

    @PostMapping("/requests/{id}/refuse")
    public ApiResponse<PrivacyRequestResponse> refuse(@PathVariable Long id, @RequestBody RefuseRequest request,
                                                      CurrentUser user) {
        return ok(requests.refuse(id, request.reason(), user.actor()));
    }

    @GetMapping("/settings")
    public ApiResponse<PrivacySettings> settings() {
        return ok(settings.settings());
    }

    @PutMapping("/settings")
    public ApiResponse<PrivacySettings> save(@Valid @RequestBody PrivacySettingsRequest request, CurrentUser user) {
        return ok(settings.save(request.toSettings(), user.actor()));
    }

    @GetMapping("/notices")
    public ApiResponse<List<PrivacyNotice>> notices() {
        return ok(settings.notices());
    }

    @PostMapping("/notices")
    public ResponseEntity<ApiResponse<PrivacyNotice>> publish(@RequestBody PublishNoticeRequest request,
                                                              CurrentUser user) {
        return created(settings.publish(request.version(), request.content(), user.actor()));
    }
}
