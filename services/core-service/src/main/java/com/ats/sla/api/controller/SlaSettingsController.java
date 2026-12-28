package com.ats.sla.api.controller;

import com.ats.shared.security.CurrentUser;
import com.ats.shared.security.access.Permissions;
import com.ats.shared.security.access.RequiresPermission;
import com.ats.shared.web.ApiResponse;
import com.ats.shared.web.BaseController;
import com.ats.sla.api.request.SlaSettingsRequest;
import com.ats.sla.api.response.SlaSettingsResponse;
import com.ats.sla.application.usecase.ManageSlaSettingsUseCase;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** UC-04.8 Configure Stage Time Limits. */
@RestController
@RequestMapping("/api/v1/stage-time-limits")
@RequiresPermission(Permissions.STAGE_TIME_LIMIT_MANAGE)
public class SlaSettingsController extends BaseController {

    private final ManageSlaSettingsUseCase useCase;

    public SlaSettingsController(ManageSlaSettingsUseCase useCase) {
        this.useCase = useCase;
    }

    @GetMapping
    public ApiResponse<SlaSettingsResponse> get() {
        return ok(SlaSettingsResponse.of(useCase.get()));
    }

    @PutMapping
    public ApiResponse<SlaSettingsResponse> save(@RequestBody SlaSettingsRequest request, CurrentUser user) {
        return ok(SlaSettingsResponse.of(useCase.save(request.toSettings(), user.actor())));
    }
}
