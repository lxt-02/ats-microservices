package com.ats.sla.api.controller;

import com.ats.shared.security.CurrentUser;
import com.ats.shared.security.access.Permissions;
import com.ats.shared.security.access.RequiresPermission;
import com.ats.shared.web.ApiResponse;
import com.ats.shared.web.BaseController;
import com.ats.shared.web.PageResponse;
import com.ats.sla.api.request.ListOverdueRequest;
import com.ats.sla.application.response.OverdueApplicationResponse;
import com.ats.sla.application.response.SlaAlertResponse;
import com.ats.sla.application.usecase.QueryStageClocksUseCase;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** UC-02.24 Monitor Overdue Applications. */
@RestController
@RequestMapping("/api/v1/overdue-applications")
@RequiresPermission(Permissions.OVERDUE_APPLICATION_VIEW)
public class OverdueApplicationsController extends BaseController {

    private final QueryStageClocksUseCase useCase;

    public OverdueApplicationsController(QueryStageClocksUseCase useCase) {
        this.useCase = useCase;
    }

    @GetMapping
    public ApiResponse<PageResponse<OverdueApplicationResponse>> list(ListOverdueRequest request, CurrentUser user) {
        return ok(useCase.overdue(user, request.pageOrDefault(), request.sizeOrDefault()));
    }

    @GetMapping("/alerts")
    public ApiResponse<List<SlaAlertResponse>> alerts(CurrentUser user) {
        return ok(useCase.alerts(user));
    }
}
