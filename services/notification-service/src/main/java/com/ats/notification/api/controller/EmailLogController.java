package com.ats.notification.api.controller;

import com.ats.notification.api.request.SearchEmailLogRequest;
import com.ats.notification.application.response.EmailLogResponse;
import com.ats.notification.application.usecase.EmailLogUseCase;
import com.ats.shared.security.CurrentUser;
import com.ats.shared.security.access.Permissions;
import com.ats.shared.security.access.RequiresPermission;
import com.ats.shared.web.ApiResponse;
import com.ats.shared.web.PageResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** BRULE-07 email audit log. */
@RestController
@RequestMapping("/api/v1/email-logs")
@RequiresPermission(Permissions.EMAIL_LOG_VIEW)
public class EmailLogController {

    private static final int OK = HttpStatus.OK.value();

    private final EmailLogUseCase useCase;

    public EmailLogController(EmailLogUseCase useCase) {
        this.useCase = useCase;
    }

    /** Admin: any filter; recruiter / hiring manager: {@code ?applicationId=} of their jobs. */
    @GetMapping
    public ApiResponse<PageResponse<EmailLogResponse>> search(@Valid SearchEmailLogRequest request, CurrentUser user) {
        return ApiResponse.success(OK, useCase.search(request.toQuery(), user));
    }

    @GetMapping("/{id}")
    @RequiresPermission(Permissions.EMAIL_LOG_MANAGE)
    public ApiResponse<EmailLogResponse> get(@PathVariable Long id) {
        return ApiResponse.success(OK, useCase.get(id));
    }

    @PostMapping("/{id}/retry")
    @RequiresPermission(Permissions.EMAIL_LOG_MANAGE)
    public ApiResponse<EmailLogResponse> retry(@PathVariable Long id) {
        return ApiResponse.success(OK, "Email queued again.", useCase.retry(id));
    }
}
