package com.ats.auth.api.controller;

import com.ats.auth.api.http.SsoSignInCookie;
import com.ats.auth.application.response.LoginResponse;
import com.ats.auth.application.response.SsoOptionResponse;
import com.ats.auth.application.usecase.StaffLoginUseCase;
import com.ats.shared.exception.AuthenticationFailedException;
import com.ats.shared.web.ApiResponse;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * UC-00.1 "Login with Corporate ID" (public). {@code /{id}/authorize} sends the browser to the identity provider, which
 * sends it back to the portal; the portal passes code and state on to {@code /callback} and gets the ATS tokens.
 */
@RestController
@RequestMapping("/api/v1/auth/sso")
public class StaffLoginController {

    private final StaffLoginUseCase useCase;
    private final SsoSignInCookie cookie;

    public StaffLoginController(StaffLoginUseCase useCase, SsoSignInCookie cookie) {
        this.useCase = useCase;
        this.cookie = cookie;
    }

    @GetMapping("/options")
    public ApiResponse<List<SsoOptionResponse>> options() {
        return ApiResponse.success(HttpStatus.OK.value(), useCase.options());
    }

    @GetMapping("/{id}/authorize")
    public ResponseEntity<Void> authorize(@PathVariable Long id) {
        StaffLoginUseCase.Started started = useCase.start(id);
        return ResponseEntity.status(HttpStatus.FOUND)
                .location(started.authorizationUri())
                .header(HttpHeaders.SET_COOKIE, cookie.create(id, started.signIn()).toString())
                .cacheControl(CacheControl.noStore())
                .build();
    }

    @GetMapping("/callback")
    public ResponseEntity<ApiResponse<LoginResponse>> callback(
            @RequestParam(required = false) String code,
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String error,
            @CookieValue(name = SsoSignInCookie.NAME, required = false) String cookieValue,
            HttpServletResponse response) {
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.clear().toString());
        if (error != null) {
            throw new AuthenticationFailedException("The company sign-in was cancelled or denied");
        }
        SsoSignInCookie.Stored stored = cookie.parse(cookieValue)
                .orElseThrow(() -> new AuthenticationFailedException("The sign-in has expired, please try again"));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(ApiResponse.success(
                HttpStatus.OK.value(), useCase.complete(stored.configurationId(), stored.signIn(), code, state)));
    }
}
