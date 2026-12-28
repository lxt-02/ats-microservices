package com.ats.eventdelivery.api.controller;

import com.ats.eventdelivery.api.request.DismissEventRequest;
import com.ats.eventdelivery.api.request.ReplayEventsRequest;
import com.ats.eventdelivery.application.response.FailedEventResponse;
import com.ats.eventdelivery.application.usecase.ManageFailedEventsUseCase;
import com.ats.shared.security.CurrentUser;
import com.ats.shared.security.access.Permissions;
import com.ats.shared.security.access.RequiresPermission;
import com.ats.shared.web.ApiResponse;
import com.ats.shared.web.BaseController;
import com.ats.shared.web.PageResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** UC-04.10: events that failed all their attempts, in every service. */
@RestController
@RequestMapping("/api/v1/failed-events")
@RequiresPermission(Permissions.FAILED_EVENT_MANAGE)
public class FailedEventController extends BaseController {

    private static final int MAX_SIZE = 50;

    private final ManageFailedEventsUseCase useCase;

    public FailedEventController(ManageFailedEventsUseCase useCase) {
        this.useCase = useCase;
    }

    @GetMapping
    public ApiResponse<PageResponse<FailedEventResponse>> list(@RequestParam(defaultValue = "1") int page,
                                                               @RequestParam(defaultValue = "20") int size) {
        return ok(useCase.list(Math.max(1, page), Math.clamp(size, 1, MAX_SIZE)));
    }

    @PostMapping("/replay")
    public ApiResponse<Void> replay(@Valid @RequestBody ReplayEventsRequest request, CurrentUser user) {
        useCase.replay(request.ids(), user.actor());
        return ok("The events are being processed again.", null);
    }

    @PostMapping("/{id}/dismiss")
    public ApiResponse<Void> dismiss(@PathVariable Long id, @Valid @RequestBody DismissEventRequest request,
                                     CurrentUser user) {
        useCase.dismiss(id, request.reason(), user.actor());
        return ok("The event has been dismissed.", null);
    }
}
