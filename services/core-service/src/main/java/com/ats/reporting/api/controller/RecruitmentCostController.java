package com.ats.reporting.api.controller;

import com.ats.reporting.api.request.RecruitmentCostRequest;
import com.ats.reporting.application.response.RecruitmentCostResponse;
import com.ats.reporting.application.usecase.RecruitmentCostUseCase;
import com.ats.reporting.application.usecase.RecruitmentCostUseCase.Cost;
import com.ats.shared.security.CurrentUser;
import com.ats.shared.security.access.Permissions;
import com.ats.shared.security.access.RequiresPermission;
import com.ats.shared.web.ApiResponse;
import com.ats.shared.web.BaseController;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/** Money spent on recruiting, the base of the cost per hire. */
@RestController
@RequestMapping("/api/v1/recruitment-costs")
@RequiresPermission(Permissions.RECRUITMENT_COST_MANAGE)
public class RecruitmentCostController extends BaseController {

    private final RecruitmentCostUseCase useCase;

    public RecruitmentCostController(RecruitmentCostUseCase useCase) {
        this.useCase = useCase;
    }

    @GetMapping
    public ApiResponse<List<RecruitmentCostResponse>> list(@RequestParam(required = false) LocalDate from,
                                                           @RequestParam(required = false) LocalDate to,
                                                           CurrentUser user) {
        return ok(useCase.list(from, to, user));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<RecruitmentCostResponse>> create(
            @Valid @RequestBody RecruitmentCostRequest request, CurrentUser user) {
        return created(useCase.create(cost(request), user));
    }

    @PutMapping("/{id}")
    public ApiResponse<RecruitmentCostResponse> update(@PathVariable Long id,
                                                       @Valid @RequestBody RecruitmentCostRequest request,
                                                       CurrentUser user) {
        return ok(useCase.update(id, cost(request), user));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id, CurrentUser user) {
        useCase.delete(id, user);
        return ResponseEntity.noContent().build();
    }

    private static Cost cost(RecruitmentCostRequest request) {
        return new Cost(request.date(), request.amount(), request.source(), request.jobId(), request.description());
    }
}
