package com.ats.notification.api.controller;

import com.ats.notification.api.request.DecisionEmailRequest;
import com.ats.notification.api.request.InterviewResultEmailRequest;
import com.ats.notification.api.request.ShareProfileRequest;
import com.ats.notification.application.response.BatchEmailResponse;
import com.ats.notification.application.usecase.HiringManagerEmailActionUseCase;
import com.ats.notification.application.usecase.SendCandidateEmailsUseCase;
import com.ats.shared.security.CurrentUser;
import com.ats.shared.security.access.Permissions;
import com.ats.shared.security.access.RequiresPermission;
import com.ats.shared.web.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** Emails the recruiter triggers: interview results (UC-02.14), decisions (UC-02.17), HM profile share (UC-03.1). */
@RestController
@RequestMapping("/api/v1/notifications")
@RequiresPermission(Permissions.CANDIDATE_EMAIL_SEND)
public class NotificationController {

    private static final int ACCEPTED = HttpStatus.ACCEPTED.value();

    private final SendCandidateEmailsUseCase sendCandidateEmailsUseCase;
    private final HiringManagerEmailActionUseCase hiringManagerEmailActionUseCase;

    public NotificationController(SendCandidateEmailsUseCase sendCandidateEmailsUseCase,
                                  HiringManagerEmailActionUseCase hiringManagerEmailActionUseCase) {
        this.sendCandidateEmailsUseCase = sendCandidateEmailsUseCase;
        this.hiringManagerEmailActionUseCase = hiringManagerEmailActionUseCase;
    }

    @PostMapping("/interview-results")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public ApiResponse<BatchEmailResponse> interviewResults(@Valid @RequestBody InterviewResultEmailRequest request,
                                                            CurrentUser user) {
        return ApiResponse.success(ACCEPTED, "Emails are being sent.",
                sendCandidateEmailsUseCase.sendInterviewResults(request.interviewIds(), user));
    }

    @PostMapping("/decisions")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public ApiResponse<BatchEmailResponse> decisions(@Valid @RequestBody DecisionEmailRequest request,
                                                     CurrentUser user) {
        return ApiResponse.success(ACCEPTED, "Emails are being sent.",
                sendCandidateEmailsUseCase.sendDecisions(request.toCommand(), user));
    }

    @PostMapping("/hm-profile-share")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public ApiResponse<Map<String, Long>> shareProfile(@Valid @RequestBody ShareProfileRequest request,
                                                       CurrentUser user) {
        return ApiResponse.success(ACCEPTED, "Profile sent to the hiring manager.", Map.of("emailLogId",
                hiringManagerEmailActionUseCase.share(request.applicationId(), request.message(), user)));
    }
}
