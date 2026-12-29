package com.ats.shared.web;

import com.ats.shared.exception.AuthenticationFailedException;
import com.ats.shared.security.CurrentUser;
import com.ats.shared.security.jwt.JwtVerifier;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.web.servlet.HandlerInterceptor;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * Lets only other ATS services call {@code /internal/**}: they send the shared secret in {@link #HEADER}. When they act
 * for a user they also send the access token; it only tells the audit log who that is and gives no access.
 */
public class InternalApiInterceptor implements HandlerInterceptor {

    public static final String HEADER = "X-Internal-Token";

    private static final String BEARER_PREFIX = "Bearer ";

    private final byte[] expected;
    private final JwtVerifier jwt;

    public InternalApiInterceptor(String token, JwtVerifier jwt) {
        this.jwt = jwt;
        this.expected = token == null ? new byte[0] : token.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String actual = request.getHeader(HEADER);
        if (expected.length == 0 || actual == null
                || !MessageDigest.isEqual(expected, actual.getBytes(StandardCharsets.UTF_8))) {
            throw new AuthenticationFailedException("Internal authentication is required");
        }
        identifyUser(request);
        return true;
    }

    private void identifyUser(HttpServletRequest request) {
        String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authorization == null || !authorization.startsWith(BEARER_PREFIX)) {
            return;
        }
        try {
            request.setAttribute(CurrentUser.REQUEST_ATTRIBUTE,
                    jwt.verifyAccessToken(authorization.substring(BEARER_PREFIX.length()).trim()));
        } catch (AuthenticationFailedException expired) {
            // The internal token is what counts: the call goes on without a name
        }
    }
}
