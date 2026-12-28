package com.ats.interview.api.controller;

import com.ats.interview.api.request.UpdateInterviewTemplateRequest;
import com.ats.interview.application.response.InterviewTemplateResponse;
import com.ats.interview.application.usecase.ManageInterviewTemplatesUseCase;
import com.ats.shared.security.CurrentUser;
import com.ats.shared.security.access.Permissions;
import com.ats.shared.security.access.RequiresPermission;
import com.ats.shared.web.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/** UC-04.6 Interview Notes templates: managed by admins, used (listed, downloaded) by recruiters. */
@RestController
@RequestMapping("/api/v1/interview-templates")
@RequiresPermission(Permissions.INTERVIEW_TEMPLATE_VIEW)
public class InterviewTemplateController {

    private static final int OK = HttpStatus.OK.value();

    private final ManageInterviewTemplatesUseCase useCase;

    public InterviewTemplateController(ManageInterviewTemplatesUseCase useCase) {
        this.useCase = useCase;
    }

    @GetMapping
    public ApiResponse<List<InterviewTemplateResponse>> list(@RequestParam(required = false) Boolean active) {
        return ApiResponse.success(OK, useCase.list(active));
    }

    /** Form fields {@code file} (.xlsx) and optional {@code name}. */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @RequiresPermission(Permissions.INTERVIEW_TEMPLATE_MANAGE)
    public ApiResponse<InterviewTemplateResponse> upload(@RequestPart("file") MultipartFile file,
                                                         @RequestParam(required = false) String name,
                                                         CurrentUser user) {
        return ApiResponse.success(HttpStatus.CREATED.value(), useCase.upload(name, file.getOriginalFilename(),
                InterviewController.bytes(file), user.actor()));
    }

    @PutMapping("/{id}")
    @RequiresPermission(Permissions.INTERVIEW_TEMPLATE_MANAGE)
    public ApiResponse<InterviewTemplateResponse> update(@PathVariable Long id,
                                                         @Valid @RequestBody UpdateInterviewTemplateRequest request,
                                                         CurrentUser user) {
        return ApiResponse.success(OK, useCase.update(id, request.name(), request.active(), user.actor()));
    }

    @GetMapping("/{id}/file")
    public ResponseEntity<byte[]> download(@PathVariable Long id) {
        return Downloads.of(useCase.download(id));
    }
}
