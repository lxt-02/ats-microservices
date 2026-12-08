package com.ats.candidate.api.controller;

import com.ats.candidate.application.response.MyApplicationResponse;
import com.ats.candidate.application.usecase.ListMyApplicationsUseCase;
import com.ats.shared.security.CurrentUser;
import com.ats.shared.security.RequiresRole;
import com.ats.shared.security.Roles;
import com.ats.shared.web.ApiResponse;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Candidate portal (signed-in candidates). */
@RestController
@RequestMapping("/api/v1/me")
@RequiresRole(Roles.CANDIDATE)
public class MyApplicationsController {

    private final ListMyApplicationsUseCase listMyApplicationsUseCase;

    public MyApplicationsController(ListMyApplicationsUseCase listMyApplicationsUseCase) {
        this.listMyApplicationsUseCase = listMyApplicationsUseCase;
    }

    @GetMapping("/applications")
    public ApiResponse<List<MyApplicationResponse>> myApplications(CurrentUser user) {
        return ApiResponse.success(HttpStatus.OK.value(), listMyApplicationsUseCase.execute(user));
    }
}
