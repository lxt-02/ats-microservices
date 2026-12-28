package com.ats.job.api.controller;

import com.ats.job.api.request.CreateSkillRequest;
import com.ats.job.api.request.SkillNamesRequest;
import com.ats.job.application.response.SkillResponse;
import com.ats.job.application.usecase.ChangeSkillNamesUseCase;
import com.ats.job.application.usecase.CreateSkillUseCase;
import com.ats.job.application.usecase.ListSkillsUseCase;
import com.ats.shared.security.CurrentUser;
import com.ats.shared.security.access.Permissions;
import com.ats.shared.security.access.RequiresPermission;
import com.ats.shared.web.ApiResponse;
import com.ats.shared.web.BaseController;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Skill master data: read by every internal user (autocomplete), maintained by admins. */
@RestController
@RequestMapping("/api/v1/skills")
public class SkillController extends BaseController {

    private final ListSkillsUseCase listSkillsUseCase;
    private final CreateSkillUseCase createSkillUseCase;
    private final ChangeSkillNamesUseCase changeSkillNamesUseCase;

    public SkillController(ListSkillsUseCase listSkillsUseCase, CreateSkillUseCase createSkillUseCase,
                           ChangeSkillNamesUseCase changeSkillNamesUseCase) {
        this.listSkillsUseCase = listSkillsUseCase;
        this.createSkillUseCase = createSkillUseCase;
        this.changeSkillNamesUseCase = changeSkillNamesUseCase;
    }

    @GetMapping
    @RequiresPermission(Permissions.SKILL_VIEW)
    public ApiResponse<List<SkillResponse>> list(@RequestParam(required = false) String keyword) {
        return ok(listSkillsUseCase.execute(keyword));
    }

    @PostMapping
    @RequiresPermission(Permissions.SKILL_MANAGE)
    public ResponseEntity<ApiResponse<SkillResponse>> create(@Valid @RequestBody CreateSkillRequest request,
                                                             CurrentUser user) {
        return created(createSkillUseCase.execute(request.toCommand(), user.actor()));
    }

    @PutMapping("/{id}/alternative-names")
    @RequiresPermission(Permissions.SKILL_MANAGE)
    public ApiResponse<SkillResponse> changeNames(@PathVariable Long id,
                                                  @Valid @RequestBody SkillNamesRequest request) {
        return ok(changeSkillNamesUseCase.execute(id, request.names()));
    }
}
