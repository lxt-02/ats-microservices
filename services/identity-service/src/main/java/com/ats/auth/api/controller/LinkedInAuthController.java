package com.ats.auth.api.controller;

import com.ats.auth.api.http.LinkedInOAuthStateCookie;
import com.ats.auth.application.response.LoginResponse;
import com.ats.auth.application.usecase.LinkedInLoginUseCase;
import com.ats.shared.exception.AuthenticationFailedException;
import com.ats.shared.web.ApiResponse;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** UC-01.8 LinkedIn sign-in (public): GET /authorize → 302 to LinkedIn; GET /callback → ATS tokens. */
@RestController
@RequestMapping("/api/v1/auth/linkedin")
public class LinkedInAuthController {

    private final LinkedInLoginUseCase useCase;
    private final LinkedInOAuthStateCookie stateCookie;

    public LinkedInAuthController(LinkedInLoginUseCase useCase, LinkedInOAuthStateCookie stateCookie) {
        this.useCase = useCase;
        this.stateCookie = stateCookie;
    }

    @GetMapping("/authorize")
    public ResponseEntity<Void> authorize(@RequestParam(required = false) String redirectUri) {
        LinkedInLoginUseCase.Authorization authorization = useCase.start(redirectUri);
        return ResponseEntity.status(HttpStatus.FOUND)
                .location(authorization.authorizationUri())
                .header(HttpHeaders.SET_COOKIE, stateCookie.create(authorization.state(),
                        authorization.redirectUri()).toString())
                .cacheControl(CacheControl.noStore())
                .build();
    }

    @GetMapping("/callback")
    public ResponseEntity<ApiResponse<LoginResponse>> callback(
            @RequestParam(required = false) String code,
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String error,
            @CookieValue(name = LinkedInOAuthStateCookie.NAME, required = false) String cookie,
            HttpServletResponse response) {
        response.addHeader(HttpHeaders.SET_COOKIE, stateCookie.clear().toString());
        if (error != null) {
            throw new AuthenticationFailedException("LinkedIn sign-in was cancelled or denied");
        }
        LinkedInOAuthStateCookie.StoredState stored = stateCookie.parse(cookie)
                .orElseThrow(() -> new AuthenticationFailedException("Login session has expired, please try again"));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(ApiResponse.success(
                HttpStatus.OK.value(), useCase.complete(code, state, stored.state(), stored.redirectUri())));
    }
}
