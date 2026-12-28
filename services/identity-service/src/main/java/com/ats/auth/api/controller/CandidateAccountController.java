package com.ats.auth.api.controller;

import com.ats.auth.api.request.ForgotPasswordRequest;
import com.ats.auth.api.request.PasswordLoginRequest;
import com.ats.auth.api.request.RegisterRequest;
import com.ats.auth.api.request.ResetPasswordRequest;
import com.ats.auth.api.request.VerifyEmailRequest;
import com.ats.auth.application.response.LoginResponse;
import com.ats.auth.application.usecase.CandidateAccountUseCase;
import com.ats.shared.security.CurrentUser;
import com.ats.shared.security.access.Permissions;
import com.ats.shared.security.access.RequiresPermission;
import com.ats.shared.web.ApiResponse;
import com.ats.user.application.response.UserResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Candidate accounts with email and password (UC-01.7, UC-01.9, UC-01.10). Public except the resend endpoint. */
@RestController
@RequestMapping("/api/v1/auth")
public class CandidateAccountController {

    private final CandidateAccountUseCase useCase;

    public CandidateAccountController(CandidateAccountUseCase useCase) {
        this.useCase = useCase;
    }

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<LoginResponse>> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(HttpStatus.CREATED.value(),
                        "Account created. Check your inbox to verify your email.",
                        useCase.register(request.fullName(), request.email(), request.password())));
    }

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<LoginResponse>> login(@Valid @RequestBody PasswordLoginRequest request,
                                                            HttpServletRequest http) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(HttpStatus.OK.value(), useCase.login(request.email(), request.password(),
                        http.getRemoteAddr())));
    }

    @PostMapping("/password/forgot")
    public ResponseEntity<ApiResponse<Void>> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        useCase.requestPasswordReset(request.email());
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(ApiResponse.success(HttpStatus.ACCEPTED.value(),
                "If an account exists for this email, a reset link has been sent.", null));
    }

    @PostMapping("/password/reset")
    public ApiResponse<Void> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        useCase.resetPassword(request.token(), request.newPassword());
        return ApiResponse.success(HttpStatus.OK.value(), "Your password has been changed. Please sign in.", null);
    }

    @PostMapping("/email/verify")
    public ApiResponse<UserResponse> verifyEmail(@Valid @RequestBody VerifyEmailRequest request) {
        return ApiResponse.success(HttpStatus.OK.value(), "Your email is verified.", useCase.verifyEmail(request.token()));
    }

    /** Signed-in candidate asks for a new verification link. */
    @PostMapping("/me/email-verification")
    @RequiresPermission(Permissions.EMAIL_VERIFICATION_RESEND)
    public ResponseEntity<ApiResponse<Void>> resendVerification(CurrentUser user) {
        useCase.resendVerification(user);
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(ApiResponse.success(HttpStatus.ACCEPTED.value(),
                "If your email is not verified yet, a new link has been sent.", null));
    }
}
