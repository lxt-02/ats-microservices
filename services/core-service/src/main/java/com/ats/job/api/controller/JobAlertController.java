package com.ats.job.api.controller;

import com.ats.job.api.request.JobAlertRequest;
import com.ats.job.application.contract.JobAlertEmail;
import com.ats.job.application.response.JobAlertResponse;
import com.ats.job.application.usecase.ManageJobAlertsUseCase;
import com.ats.shared.web.ApiResponse;
import com.ats.shared.web.BaseController;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Career Site "Get Notified When Jobs Open", and the emails for notification-service. */
@RestController
public class JobAlertController extends BaseController {

    private static final String PATH = "/api/v1/public/job-alerts";

    private final ManageJobAlertsUseCase useCase;

    public JobAlertController(ManageJobAlertsUseCase useCase) {
        this.useCase = useCase;
    }

    @PostMapping(PATH)
    public ResponseEntity<ApiResponse<Void>> subscribe(@Valid @RequestBody JobAlertRequest request) {
        useCase.subscribe(request.email(), request.keyword(), request.departmentId(), request.location());
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(ApiResponse.success(HttpStatus.ACCEPTED.value(),
                "Please check your inbox and confirm your email address.", null));
    }

    @GetMapping(PATH + "/{token}")
    public ApiResponse<JobAlertResponse> view(@PathVariable String token) {
        return ok(useCase.view(token));
    }

    @PostMapping(PATH + "/{token}/confirm")
    public ApiResponse<JobAlertResponse> confirm(@PathVariable String token) {
        return ok("You will hear from us when a matching job opens.", useCase.confirm(token));
    }

    @DeleteMapping(PATH + "/{token}")
    public ApiResponse<Void> cancel(@PathVariable String token) {
        useCase.cancel(token);
        return ok("You will not receive job alerts any more.", null);
    }

    @GetMapping("/internal/job-alerts/{id}/email")
    public JobAlertEmail email(@PathVariable Long id, @RequestParam(defaultValue = "") List<Long> jobIds) {
        return useCase.email(id, jobIds);
    }
}
