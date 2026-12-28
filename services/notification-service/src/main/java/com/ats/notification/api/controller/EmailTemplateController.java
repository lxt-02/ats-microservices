package com.ats.notification.api.controller;

import com.ats.notification.api.request.PreviewEmailTemplateRequest;
import com.ats.notification.api.request.UpdateEmailTemplateRequest;
import com.ats.notification.application.response.EmailPreviewResponse;
import com.ats.notification.application.response.EmailTemplateResponse;
import com.ats.notification.application.usecase.ManageEmailTemplatesUseCase;
import com.ats.notification.domain.enums.EmailType;
import com.ats.shared.security.CurrentUser;
import com.ats.shared.security.access.Permissions;
import com.ats.shared.security.access.RequiresPermission;
import com.ats.shared.web.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** UC-04.4: admins edit templates; recruiters read and preview them before a batch send (UC-02.14 step 3). */
@RestController
@RequestMapping("/api/v1/email-templates")
@RequiresPermission(Permissions.EMAIL_TEMPLATE_VIEW)
public class EmailTemplateController {

    private static final int OK = HttpStatus.OK.value();

    private final ManageEmailTemplatesUseCase useCase;

    public EmailTemplateController(ManageEmailTemplatesUseCase useCase) {
        this.useCase = useCase;
    }

    @GetMapping
    public ApiResponse<List<EmailTemplateResponse>> list() {
        return ApiResponse.success(OK, useCase.list());
    }

    @GetMapping("/{type}")
    public ApiResponse<EmailTemplateResponse> get(@PathVariable EmailType type) {
        return ApiResponse.success(OK, useCase.get(type));
    }

    @PutMapping("/{type}")
    @RequiresPermission(Permissions.EMAIL_TEMPLATE_MANAGE)
    public ApiResponse<EmailTemplateResponse> update(@PathVariable EmailType type,
                                                     @Valid @RequestBody UpdateEmailTemplateRequest request,
                                                     CurrentUser user) {
        return ApiResponse.success(OK, useCase.update(type, request.name(), request.subject(), request.bodyHtml(),
                request.active(), user.actor()));
    }

    @PostMapping("/{type}/preview")
    public ApiResponse<EmailPreviewResponse> preview(@PathVariable EmailType type,
                                                     @Valid @RequestBody(required = false)
                                                     PreviewEmailTemplateRequest request) {
        return ApiResponse.success(OK, useCase.preview(type, request == null ? null : request.subject(),
                request == null ? null : request.bodyHtml()));
    }
}
