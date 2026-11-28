package com.ats.notification.api.controller;

import com.ats.notification.api.request.HmActionRequest;
import com.ats.notification.application.response.HmActionResponse;
import com.ats.notification.application.usecase.HiringManagerEmailActionUseCase;
import com.ats.shared.web.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** UC-03.1 actionable email links: no login, the one-time token authorises the hiring manager. */
@RestController
@RequestMapping("/api/v1/public/hm-actions")
public class HmActionController {

    private static final int OK = HttpStatus.OK.value();

    private final HiringManagerEmailActionUseCase useCase;

    public HmActionController(HiringManagerEmailActionUseCase useCase) {
        this.useCase = useCase;
    }

    @GetMapping("/{token}")
    public ApiResponse<HmActionResponse> view(@PathVariable String token) {
        return ApiResponse.success(OK, useCase.view(token));
    }

    @PostMapping("/{token}")
    public ApiResponse<HmActionResponse> decide(@PathVariable String token,
                                                @Valid @RequestBody HmActionRequest request) {
        return ApiResponse.success(OK, "Thank you, your decision has been recorded.",
                useCase.decide(token, request.decision().name(), request.comment()));
    }
}
